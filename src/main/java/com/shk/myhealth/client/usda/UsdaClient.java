package com.shk.myhealth.client.usda;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;

/**
 * Reads foods from the USDA's FoodData Central (https://fdc.nal.usda.gov/api-guide), without its
 * <em>Branded</em> collection. Foods without one of the four values are left out: an empty value
 * is not a 0. The logs never have the key or what the user searches.
 * <p>
 * It hides the USDA's JSON and errors: outside this package there are only its methods, what they
 * return and {@link UsdaException}.
 */
@Component
public class UsdaClient {

	public static final int PAGE_SIZE = 20;

	private static final Logger log = LoggerFactory.getLogger(UsdaClient.class);

	private static final String URL = "https://api.nal.usda.gov/fdc/v1";
	private static final List<String> COLLECTIONS = List.of("Foundation", "SR Legacy", "Survey (FNDDS)");

	private static final int PROTEIN = 1003;
	private static final int FAT = 1004;
	private static final int CARBS = 1005;
	/** The calories are under one of these, best first: measured, or calculated with the specific or general factors. */
	private static final List<Integer> KCAL = List.of(1008, 2048, 2047);

	/** Portions for the USDA's own use, which mean nothing to a user. */
	private static final List<String> INTERNAL_PORTIONS = List.of("quantity not specified", "guideline amount", "racc",
			"nlea");
	private static final String NO_UNIT = "undetermined";

	/** Sometimes the USDA answers 400 to a correct request, and the same one works right after. */
	private static final int MAX_TRIES = 3;

	/** Each try has its own virtual thread, so the wait can end at any moment. */
	private static final ExecutorService THREADS = Executors.newVirtualThreadPerTaskExecutor();

	private final RestClient restClient;
	private final Duration timeLimit;

	/** @param timeLimit the most a user waits, with all the tries */
	public UsdaClient(RestClient.Builder builder, @Value("${myhealth.usda.api-key}") String apiKey,
			@Value("${spring.http.clients.read-timeout}") Duration timeLimit) {
		this.timeLimit = timeLimit;
		// In a header: a URL can end up in a log.
		this.restClient = builder.baseUrl(URL).defaultHeader("X-Api-Key", apiKey).build();
	}

	/**
	 * @param foods one page, sometimes with fewer than {@link #PAGE_SIZE} because of the ones left out
	 * @param total all the results, also the ones left out
	 */
	public record SearchPage(List<UsdaFood> foods, long total) {
	}

	/** @param page from 0 */
	public SearchPage search(String query, int page) {
		SearchAnswer answer = call(() -> restClient.get()
				.uri(uri -> uri.path("/foods/search")
						.queryParam("query", "{query}")
						.queryParam("dataType", "{collections}")
						.queryParam("pageSize", PAGE_SIZE)
						.queryParam("pageNumber", page + 1)
						.build(query, String.join(",", COLLECTIONS)))
				.retrieve().body(SearchAnswer.class));
		if (answer == null || answer.foods() == null) {
			throw unavailable("an answer without foods");
		}
		List<UsdaFood> foods = answer.foods().stream()
				.map(food -> food(food.fdcId(), food.description(), food.dataType(), values(food.foodNutrients()), List.of()))
				.flatMap(Optional::stream).toList();
		return new SearchPage(foods, answer.totalHits());
	}

	/** @return empty when it doesn't exist, is a packaged product or doesn't have the four values */
	public Optional<UsdaFood> find(Long fdcId) {
		FoodAnswer food;
		try {
			food = call(() -> restClient.get().uri("/food/{fdcId}", fdcId).retrieve()
					.onStatus(status -> status.isSameCodeAs(HttpStatus.NOT_FOUND), (request, response) -> {
						throw new NotFoundException();
					}).body(FoodAnswer.class));
		} catch (NotFoundException ex) {
			return Optional.empty();
		}
		if (food == null) {
			throw unavailable("an empty answer");
		}
		return food(food.fdcId(), food.description(), food.dataType(), values(food.foodNutrients()),
				portions(food.foodPortions()));
	}

	/**
	 * Repeats only a 400, at once: it isn't a sign of a busy service, and the user is waiting. The time limit is for all
	 * the tries together: when it ends, the one in progress is cancelled.
	 */
	private <T> T call(Callable<T> request) {
		long end = System.nanoTime() + timeLimit.toNanos();
		for (int attempt = 1;; attempt++) {
			Future<T> answer = THREADS.submit(request);
			try {
				return answer.get(end - System.nanoTime(), TimeUnit.NANOSECONDS);
			} catch (ExecutionException ex) {
				if (!hasStatus(ex.getCause(), HttpStatus.BAD_REQUEST) || attempt == MAX_TRIES) {
					throw failure(ex.getCause());
				}
				log.warn("USDA: status 400 in try {} of {}, repeating it", attempt, MAX_TRIES);
			} catch (TimeoutException ex) {
				answer.cancel(true);
				throw unavailable("no answer in " + timeLimit.toMillis() + " ms, try " + attempt);
			} catch (InterruptedException ex) {
				answer.cancel(true);
				Thread.currentThread().interrupt();
				throw unavailable("interrupted");
			}
		}
	}

	private static boolean hasStatus(Throwable cause, HttpStatus status) {
		return cause instanceof RestClientResponseException ex && ex.getStatusCode().isSameCodeAs(status);
	}

	/**
	 * Any failure of the USDA is a {@link UsdaException}. Only its type is logged: the message has the URL, with the
	 * search.
	 */
	private static RuntimeException failure(Throwable cause) {
		if (hasStatus(cause, HttpStatus.TOO_MANY_REQUESTS)) {
			log.warn("USDA: too many requests in the last hour");
			return new UsdaException("usda.limit", "Too many searches in the last hour. Try again later.");
		}
		if (cause instanceof RestClientResponseException ex) {
			return unavailable("status " + ex.getStatusCode().value());
		}
		if (cause instanceof RestClientException) {
			return unavailable(cause.getClass().getSimpleName());
		}
		return cause instanceof RuntimeException ex ? ex : new IllegalStateException(cause);
	}

	private static UsdaException unavailable(String reason) {
		log.error("USDA not available: {}", reason);
		return new UsdaException("usda.unavailable", "The USDA's service can't answer now. Try again later.");
	}

	private static Optional<UsdaFood> food(Long fdcId, String name, String collection, Map<Integer, BigDecimal> values,
			List<Portion> portions) {
		BigDecimal kcal = KCAL.stream().map(values::get).filter(Objects::nonNull).findFirst().orElse(null);
		BigDecimal protein = values.get(PROTEIN);
		BigDecimal carbs = values.get(CARBS);
		BigDecimal fat = values.get(FAT);
		if (kcal == null || protein == null || carbs == null || fat == null || !COLLECTIONS.contains(collection)) {
			return Optional.empty();
		}
		return Optional.of(new UsdaFood(fdcId, name, collection, new Nutrients(kcal, protein, carbs, fat), portions));
	}

	private static Map<Integer, BigDecimal> values(List<NutrientAnswer> nutrients) {
		Map<Integer, BigDecimal> values = new HashMap<>();
		for (NutrientAnswer nutrient : nutrients == null ? List.<NutrientAnswer>of() : nutrients) {
			if (nutrient.id() != null && nutrient.number() != null) {
				// The carbohydrates are what is left of the 100 g, and can come out a bit below 0.
				values.put(nutrient.id(), nutrient.number().max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
			}
		}
		return values;
	}

	private static List<Portion> portions(List<PortionAnswer> answers) {
		if (answers == null) {
			return List.of();
		}
		List<Portion> portions = new ArrayList<>();
		TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		answers.stream().sorted(Comparator.comparing(PortionAnswer::sequenceNumber,
				Comparator.nullsLast(Comparator.naturalOrder()))).forEach(answer -> {
					String name = answer.name();
					if (portions.size() < Limits.MAX_PORTIONS && isUseful(name, answer.gramWeight()) && names.add(name)) {
						portions.add(new Portion(name, answer.gramWeight().setScale(2, RoundingMode.HALF_UP)));
					}
				});
		return portions;
	}

	private static boolean isUseful(String name, BigDecimal grams) {
		return !name.isBlank() && grams != null && grams.compareTo(new BigDecimal(Limits.MIN_PORTION_AMOUNT)) >= 0
				&& grams.compareTo(new BigDecimal(Limits.MAX_PORTION_AMOUNT)) <= 0
				&& INTERNAL_PORTIONS.stream().noneMatch(name.toLowerCase(Locale.ROOT)::contains);
	}

	private static final class NotFoundException extends RuntimeException {
	}

	// The USDA's JSON, only the fields the app uses.

	private record SearchAnswer(long totalHits, List<FoundFood> foods) {
	}

	private record FoundFood(Long fdcId, String description, String dataType, List<NutrientAnswer> foodNutrients) {
	}

	private record FoodAnswer(Long fdcId, String description, String dataType, List<NutrientAnswer> foodNutrients,
			List<PortionAnswer> foodPortions) {
	}

	/** A search has {@code nutrientId} and {@code value}; one food has {@code nutrient} and {@code amount}. */
	private record NutrientAnswer(Integer nutrientId, BigDecimal value, NutrientId nutrient, BigDecimal amount) {

		private record NutrientId(Integer id) {
		}

		Integer id() {
			return nutrient == null ? nutrientId : nutrient.id();
		}

		BigDecimal number() {
			return nutrient == null ? value : amount;
		}
	}

	private record PortionAnswer(BigDecimal amount, String modifier, String portionDescription, Unit measureUnit,
			BigDecimal gramWeight, Integer sequenceNumber) {

		private record Unit(String name) {
		}

		/** "1 cup, mashed", in one field or in several, depending on the collection. Blank = without a name. */
		String name() {
			String name;
			if (portionDescription != null && !portionDescription.isBlank()) {
				name = portionDescription.strip();
			} else {
				String unit = measureUnit == null || NO_UNIT.equals(measureUnit.name()) ? null : measureUnit.name();
				String text = String.join(", ", Stream.of(unit, modifier)
						.filter(part -> part != null && !part.isBlank()).toList());
				name = text.isEmpty() || amount == null ? text : amount.stripTrailingZeros().toPlainString() + " " + text;
			}
			return name.length() <= Limits.MAX_PORTION_NAME ? name : name.substring(0, Limits.MAX_PORTION_NAME).strip();
		}
	}
}
