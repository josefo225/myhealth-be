package com.shk.myhealth.client.usda;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;

/** With the JSON the USDA really sends (shortened), never calling it. */
class UsdaClientTest {

	private static final String ALL = "{\"nutrientId\":1003,\"value\":0.74},{\"nutrientId\":1004,\"value\":0.28},"
			+ "{\"nutrientId\":1005,\"value\":22.71}";

	private MockRestServiceServer usda;
	private UsdaClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		usda = MockRestServiceServer.bindTo(builder).build();
		client = new UsdaClient(builder, "the-key", Duration.ofSeconds(5));
	}

	@Test
	void searchSendsTheKeyInAHeaderAndThePageFrom1() {
		usda.expect(queryParam("query", "2%25%20milk")).andExpect(queryParam("pageNumber", "3"))
				.andExpect(queryParam("pageSize", "20"))
				.andExpect(queryParam("dataType", "Foundation%2CSR%20Legacy%2CSurvey%20%28FNDDS%29"))
				.andExpect(header("X-Api-Key", "the-key"))
				.andRespond(json("{\"totalHits\": 0, \"foods\": []}"));

		assertThat(client.search("2% milk", 2).foods()).isEmpty();
		usda.verify();
	}

	@Test
	void searchReturnsTheFourValues() {
		usda.expect(anything()).andRespond(json(search("Survey (FNDDS)", ALL + ",{\"nutrientId\":1008,\"value\":97}")));

		UsdaClient.SearchPage page = client.search("banana", 0);

		assertThat(page.total()).isEqualTo(41);
		assertThat(page.foods()).singleElement().satisfies(food -> {
			assertThat(food.fdcId()).isEqualTo(7);
			assertThat(food.name()).isEqualTo("Banana, raw");
			assertThat(food.collection()).isEqualTo("Survey (FNDDS)");
			assertThat(food.per100()).isEqualTo(nutrients("97.00", "0.74", "22.71", "0.28"));
		});
	}

	@Test
	void theCaloriesCanBeUnderTheOtherTwoNames() {
		assertThat(kcal(",{\"nutrientId\":2047,\"value\":23.9398}")).isEqualByComparingTo("23.94");
		assertThat(kcal(",{\"nutrientId\":2047,\"value\":23},{\"nutrientId\":2048,\"value\":21}"))
				.isEqualByComparingTo("21");
		assertThat(kcal(",{\"nutrientId\":2048,\"value\":21},{\"nutrientId\":1008,\"value\":20}"))
				.isEqualByComparingTo("20");
	}

	@Test
	void foodsWithoutAValueAreLeftOut() {
		// 1062 is the energy in kJ: never used as calories.
		for (String values : new String[] { ALL, ALL + ",{\"nutrientId\":1062,\"value\":400}", "{\"nutrientId\":1008,\"value\":97}",
				ALL + ",{\"nutrientId\":1008}", "" }) {
			setUp();
			usda.expect(anything()).andRespond(json(search("Foundation", values)));

			UsdaClient.SearchPage page = client.search("oil", 0);

			assertThat(page.foods()).as(values).isEmpty();
			assertThat(page.total()).isEqualTo(41);
		}
	}

	@Test
	void slightlyNegativeCarbohydratesAreZero() {
		usda.expect(anything()).andRespond(json(search("Foundation", """
				{"nutrientId":1008,"value":100},{"nutrientId":1003,"value":20},{"nutrientId":1004,"value":2},
				{"nutrientId":1005,"value":-0.3}""")));

		assertThat(client.search("fish", 0).foods().get(0).per100().carbsGrams()).isEqualByComparingTo("0");
	}

	@Test
	void findReadsThePortionsOfEachCollection() {
		usda.expect(header("X-Api-Key", "the-key")).andRespond(json(food("SR Legacy", """
				{"sequenceNumber": 9, "gramWeight": 126, "portionDescription": "Quantity not specified"},
				{"sequenceNumber": 8, "gramWeight": 2.5, "portionDescription": "Guideline amount per fl oz of beverage"},
				{"sequenceNumber": 7, "gramWeight": 140, "amount": 1, "measureUnit": {"name": "RACC"}},
				{"sequenceNumber": 6, "gramWeight": 126, "amount": 1, "modifier": "NLEA serving", "measureUnit": {"name": "undetermined"}},
				{"sequenceNumber": 5, "gramWeight": 115, "amount": 1, "modifier": "Peeled", "measureUnit": {"name": "Banana"}},
				{"sequenceNumber": 4, "gramWeight": 75.125, "amount": 0.5, "modifier": "cup, sliced", "measureUnit": {"name": "undetermined"}},
				{"sequenceNumber": 3, "gramWeight": 999, "portionDescription": "1 CUP, mashed"},
				{"sequenceNumber": 2, "gramWeight": 225, "portionDescription": "1 cup, mashed", "modifier": "10118"},
				{"sequenceNumber": 1, "portionDescription": "1 slice"},
				{"gramWeight": 5000.1, "portionDescription": "1 truck"},
				{"gramWeight": 10, "amount": 1, "measureUnit": {"name": "undetermined"}}
				""")));

		UsdaFood food = client.find(7L).orElseThrow();

		assertThat(food.per100()).isEqualTo(nutrients("97.00", "0.74", "22.71", "0.28"));
		assertThat(food.portions()).containsExactly(portion("1 cup, mashed", "225.00"), portion("0.5 cup, sliced", "75.13"),
				portion("1 Banana, Peeled", "115.00"));
	}

	@Test
	void portionsRespectTheLimits() {
		String many = IntStream.rangeClosed(1, 31)
				.mapToObj(i -> "{\"gramWeight\": " + i + ", \"portionDescription\": \"" + i + "x".repeat(150) + "\"}")
				.collect(Collectors.joining(","));
		usda.expect(anything()).andRespond(json(food("Foundation", many)));

		assertThat(client.find(7L).orElseThrow().portions()).hasSize(30)
				.allSatisfy(portion -> assertThat(portion.name()).hasSize(100));
	}

	@Test
	void anUnknownOrPackagedFoodIsNotFound() {
		usda.expect(anything()).andRespond(withStatus(HttpStatus.NOT_FOUND));
		assertThat(client.find(7L)).isEmpty();

		setUp();
		usda.expect(anything()).andRespond(json(food("Branded", "")));
		assertThat(client.find(7L)).isEmpty();
	}

	@Test
	void eachFailureHasItsCode() {
		assertThat(failure(withStatus(HttpStatus.TOO_MANY_REQUESTS))).isEqualTo("usda.limit");
		assertThat(failure(withStatus(HttpStatus.FORBIDDEN))).isEqualTo("usda.unavailable");
		assertThat(failure(withStatus(HttpStatus.NOT_FOUND))).isEqualTo("usda.unavailable");
		assertThat(failure(withStatus(HttpStatus.BAD_GATEWAY))).isEqualTo("usda.unavailable");
		assertThat(failure(withException(new IOException("timeout")))).isEqualTo("usda.unavailable");
		assertThat(failure(withSuccess("<html>", MediaType.TEXT_HTML))).isEqualTo("usda.unavailable");
		assertThat(failure(json("not json"))).isEqualTo("usda.unavailable");
		assertThat(failure(json("{}"))).isEqualTo("usda.unavailable");
	}

	private String failure(ResponseCreator answer) {
		setUp();
		usda.expect(anything()).andRespond(answer);
		String[] code = new String[1];
		assertThatThrownBy(() -> client.search("banana", 0))
				.isInstanceOfSatisfying(UsdaException.class, ex -> code[0] = ex.getCode());
		return code[0];
	}

	private BigDecimal kcal(String energy) {
		setUp();
		usda.expect(anything()).andRespond(json(search("Foundation", ALL + energy)));
		return client.search("pepper", 0).foods().get(0).per100().kcal();
	}

	private static String search(String collection, String nutrients) {
		return """
				{"totalHits": 41, "currentPage": 1, "foods": [{"fdcId": 7, "description": "Banana, raw", "dataType": "%s",
				 "score": 1.5, "foodNutrients": [%s]}]}""".formatted(collection, nutrients);
	}

	private static String food(String collection, String portions) {
		return """
				{"fdcId": 7, "description": "Banana, raw", "dataType": "%s", "foodClass": "Survey",
				 "foodNutrients": [{"nutrient": {"id": 1003, "name": "Protein"}, "amount": 0.74},
				  {"nutrient": {"id": 1004}, "amount": 0.28}, {"nutrient": {"id": 1005}, "amount": 22.71},
				  {"nutrient": {"id": 1008}, "amount": 97}, {"nutrient": {"id": 1062}, "amount": 406}],
				 "foodPortions": [%s]}""".formatted(collection, portions);
	}

	private static ResponseCreator json(String body) {
		return withSuccess(body, MediaType.APPLICATION_JSON);
	}

	private static Nutrients nutrients(String kcal, String protein, String carbs, String fat) {
		return new Nutrients(new BigDecimal(kcal), new BigDecimal(protein), new BigDecimal(carbs), new BigDecimal(fat));
	}

	private static Portion portion(String name, String amount) {
		return new Portion(name, new BigDecimal(amount));
	}
}
