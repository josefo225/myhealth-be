package com.shk.myhealth.client.usda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/** What the client does when the USDA fails, with a real HTTP server on this computer. It never calls the USDA. */
@Timeout(60)
class UsdaClientRepeatTest {

	/** Instead of a status: no answer until the test ends its wait. */
	private static final int HANGS = 0;
	/** Never reached: the tests that use it aren't about the time. */
	private static final Duration LONG = Duration.ofSeconds(30);

	private final List<String> received = new CopyOnWriteArrayList<>();
	private final Queue<Integer> answers = new ConcurrentLinkedQueue<>();
	private final CountDownLatch waited = new CountDownLatch(1);
	private final CompletableFuture<Boolean> cancelled = new CompletableFuture<>();
	private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
	private final Logger logger = (Logger) LoggerFactory.getLogger(UsdaClient.class);
	private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
	private HttpServer server;
	private volatile long delay;

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.setExecutor(threads);
		server.createContext("/", this::answer);
		server.start();
		logs.start();
		logger.addAppender(logs);
	}

	@AfterEach
	void tearDown() {
		waited.countDown();
		logger.detachAppender(logs);
		server.stop(0);
		threads.shutdownNow();
	}

	@Test
	void aGoodAnswerIsNotRepeated() {
		answers(200);

		assertThat(client(LONG).search("banana", 0).total()).isEqualTo(41);
		assertThat(received).hasSize(1);
		assertThat(messages()).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(ints = { 1, 2 })
	void theSearchWorksAfterOneOrTwo400s(int times) {
		IntStream.range(0, times).forEach(i -> answers.add(400));
		answers.add(200);

		assertThat(client(LONG).search("banana", 0).total()).isEqualTo(41);
		// The same request each time.
		assertThat(received).hasSize(times + 1).containsOnly(received.getFirst());
		assertThat(received.getFirst()).contains("query=banana");
	}

	@Test
	void oneFoodWorksAfterTwo400s() {
		answers(400, 400, 200);

		assertThat(client(LONG).find(7L)).hasValueSatisfying(food -> assertThat(food.name()).isEqualTo("Banana, raw"));
		assertThat(received).hasSize(3).containsOnly("/fdc/v1/food/7");
	}

	@Test
	void afterA400TheFoodCanBeNotFound() {
		answers(400, 404, 200);

		assertThat(client(LONG).find(7L)).isEmpty();
		assertThat(received).hasSize(2);
	}

	@Test
	void three400sAreTheErrorAndTheLogsHaveNoSearchOrKey() {
		answers(400, 400, 400, 200);

		assertThat(failure(client(LONG))).isEqualTo("usda.unavailable");
		assertThat(received).hasSize(3);
		assertThat(messages()).containsExactly("USDA: status 400 in try 1 of 3, repeating it",
				"USDA: status 400 in try 2 of 3, repeating it", "USDA not available: status 400");
		// The details of an exception would have the address, with the search.
		assertThat(logs.list).allMatch(event -> event.getThrowableProxy() == null);
	}

	@ParameterizedTest
	@ValueSource(ints = { 401, 403, 404, 429, 500, 502, 503, 504 })
	void noOtherErrorIsRepeated(int status) {
		answers(status, 200);

		assertThat(failure(client(LONG))).isEqualTo(status == 429 ? "usda.limit" : "usda.unavailable");
		assertThat(received).hasSize(1);
	}

	@Test
	void anotherErrorAfterA400EndsIt() {
		answers(400, 429, 200);

		assertThat(failure(client(LONG))).isEqualTo("usda.limit");
		assertThat(received).hasSize(2);
	}

	@Test
	void aTimeoutIsNotRepeatedAndTheRequestIsCancelled() {
		warmUp();
		answers(HANGS, 200);

		assertThat(failure(client(Duration.ofMillis(1000)))).isEqualTo("usda.unavailable");
		waited.countDown();

		// The server can't write its answer: the client closed the connection.
		assertThat(cancelled).succeedsWithin(20, TimeUnit.SECONDS).isEqualTo(true);
		assertThat(received).hasSize(1);
		assertThat(messages()).containsExactly("USDA not available: no answer in 1000 ms, try 1");
	}

	/** With a limit for each try, it would take 4 seconds. */
	@Test
	void theTimeLimitIsForAllTheTriesTogether() {
		warmUp();
		answers(400, HANGS, 200);
		delay = 1500;
		UsdaClient client = client(Duration.ofMillis(2500));

		long start = System.nanoTime();
		assertThat(failure(client)).isEqualTo("usda.unavailable");

		assertThat(Duration.ofNanos(System.nanoTime() - start))
				.isBetween(Duration.ofMillis(2500), Duration.ofMillis(3900));
		assertThat(received).hasSize(2);
		assertThat(messages()).last().isEqualTo("USDA not available: no answer in 2500 ms, try 2");
	}

	/** The first request of all is slow, and here the time matters. */
	private void warmUp() {
		answers(200);
		client(LONG).search("warm", 0);
		received.clear();
	}

	private void answers(Integer... statuses) {
		answers.addAll(List.of(statuses));
	}

	/** The next answer, with the same body for a search and for one food. */
	private void answer(HttpExchange exchange) throws IOException {
		received.add(exchange.getRequestURI().toString());
		int status = answers.remove();
		try (exchange) {
			if (status == HANGS) {
				waited.await();
				writeUntilClosed(exchange);
				return;
			}
			Thread.sleep(delay);
			byte[] body = """
					{"totalHits": 41, "foods": [], "fdcId": 7, "description": "Banana, raw", "dataType": "Foundation",
					 "foodNutrients": [{"nutrient": {"id": 1008}, "amount": 97}, {"nutrient": {"id": 1003}, "amount": 1},
					  {"nutrient": {"id": 1004}, "amount": 1}, {"nutrient": {"id": 1005}, "amount": 22}]}"""
					.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(status, body.length);
			exchange.getResponseBody().write(body);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

	private void writeUntilClosed(HttpExchange exchange) throws InterruptedException {
		try {
			exchange.sendResponseHeaders(200, 0);
			for (int i = 0; i < 500; i++) {
				exchange.getResponseBody().write(new byte[1000]);
				exchange.getResponseBody().flush();
				Thread.sleep(10);
			}
			cancelled.complete(false);
		} catch (IOException ex) {
			cancelled.complete(true);
		}
	}

	/** It sends the same requests as always, but to the server of the test. */
	private UsdaClient client(Duration timeLimit) {
		JdkClientHttpRequestFactory http = new JdkClientHttpRequestFactory();
		String address = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
		return new UsdaClient(RestClient.builder().requestFactory((uri, method) -> http.createRequest(
				URI.create(uri.toString().replace("https://api.nal.usda.gov", address)), method)), "the-key", timeLimit);
	}

	private static String failure(UsdaClient client) {
		String[] code = new String[1];
		assertThatThrownBy(() -> client.search("banana", 0))
				.isInstanceOfSatisfying(UsdaException.class, ex -> code[0] = ex.getCode());
		return code[0];
	}

	private List<String> messages() {
		return logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
	}
}
