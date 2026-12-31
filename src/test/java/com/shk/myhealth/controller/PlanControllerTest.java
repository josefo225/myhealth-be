package com.shk.myhealth.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.shk.myhealth.dto.request.PlanDayRequest;
import com.shk.myhealth.dto.request.PlanDayRequest.PlanMealRequest;
import com.shk.myhealth.dto.request.PlanExerciseRequest;
import com.shk.myhealth.dto.request.PlanItemRequest;
import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.dto.response.PlanResponse;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanDay;
import com.shk.myhealth.service.PlanService;

class PlanControllerTest {

	private static final String PATH = "/api/v1/plan";
	private static final Nutrients VALUES = new Nutrients(new BigDecimal("120"), BigDecimal.ONE, BigDecimal.ONE,
			BigDecimal.ONE);
	private static final PlanDayResponse MONDAY = new PlanDayResponse(DayOfWeek.MONDAY,
			List.of(new PlanDayResponse.PlanMeal(1L, "BREAKFAST", List.of(new PlanDayResponse.Item(null, null, null,
					new PlanDayResponse.ItemRecipe(7L, "Toast", true), new BigDecimal("0.5"), VALUES)), VALUES)),
			VALUES, List.of(new PlanDayResponse.DayExercise(Exercise.RUNNING, "KMH_10", 30, 332)), 332, null);
	private static final PlanResponse WEEK = new PlanResponse(List.of(MONDAY), 1950, new BigDecimal("80.00"),
			LocalDate.of(2026, 1, 5), true);

	private PlanService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(PlanService.class);
		mockMvc = ControllerTestSupport.mockMvc(new PlanController(service));
	}

	@Test
	void getReturnsTheWeek() throws Exception {
		when(service.get()).thenReturn(WEEK);

		mockMvc.perform(get(PATH)).andExpect(status().isOk())
				.andExpect(jsonPath("$.days[0].day").value("MONDAY"))
				.andExpect(jsonPath("$.days[0].version").value(nullValue()))
				.andExpect(jsonPath("$.targetKcal").value(1950))
				.andExpect(jsonPath("$.kilos").value(80))
				.andExpect(jsonPath("$.weightDate").value("2026-01-05"))
				.andExpect(jsonPath("$.outsideStudyAge").value(true))
				.andExpect(jsonPath("$.days[0].total.kcal").value(120))
				.andExpect(jsonPath("$.days[0].exercises[0].exercise").value("RUNNING"))
				.andExpect(jsonPath("$.days[0].exercises[0].kcal").value(332))
				.andExpect(jsonPath("$.days[0].exerciseKcal").value(332))
				.andExpect(jsonPath("$.days[0].meals[0].name").value("BREAKFAST"))
				.andExpect(jsonPath("$.days[0].meals[0].items[0].food").value(nullValue()))
				.andExpect(jsonPath("$.days[0].meals[0].items[0].recipe.name").value("Toast"))
				.andExpect(jsonPath("$.days[0].meals[0].items[0].servings").value(0.5));
	}

	@Test
	void saveReturnsTheDayOrTheConflict() throws Exception {
		PlanDayRequest request = new PlanDayRequest(List.of(new PlanMealRequest(1L, List.of(
				new PlanItemRequest(5L, null, new IngredientPortion("1 slice", new BigDecimal("2")), null, null),
				new PlanItemRequest(null, null, null, 7L, new BigDecimal("0.5"))))),
				List.of(new PlanExerciseRequest(Exercise.RUNNING, "KMH_10", 30)), null);
		when(service.save(DayOfWeek.MONDAY, request)).thenReturn(MONDAY)
				.thenThrow(new ObjectOptimisticLockingFailureException(PlanDay.class, DayOfWeek.MONDAY));
		String body = """
				{"meals": [{"mealId": 1, "items": [{"foodId": 5, "portion": {"name": "1 slice", "quantity": 2}},
				 {"recipeId": 7, "servings": 0.5}]}],
				 "exercises": [{"exercise": "RUNNING", "level": "KMH_10", "minutes": 30}], "version": null}
				""";

		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk()).andExpect(jsonPath("$.day").value("MONDAY"));
		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("conflict.version"))
				.andExpect(jsonPath("$.args.id").value("MONDAY"));
	}

	@Test
	void copyReturnsTheWeek() throws Exception {
		when(service.get()).thenReturn(WEEK);

		mockMvc.perform(copy("/MONDAY", "{\"days\": [\"FRIDAY\", \"SUNDAY\", \"FRIDAY\"]}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.days[0].day").value("MONDAY"));
		InOrder inOrder = inOrder(service);
		inOrder.verify(service).copy(DayOfWeek.MONDAY, Set.of(DayOfWeek.FRIDAY, DayOfWeek.SUNDAY));
		inOrder.verify(service).get();
	}

	@Test
	void anInvalidCopyIs400() throws Exception {
		for (String body : new String[] { "{}", "{\"days\": []}" }) {
			mockMvc.perform(copy("/MONDAY", body)).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.errors.days.code").value("NotEmpty"));
		}
		mockMvc.perform(copy("/MONDAY", "{\"days\": [null]}")).andExpect(status().isBadRequest());
		mockMvc.perform(copy("/MONDAY", "{\"days\": [\"TODAY\"]}")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
		mockMvc.perform(copy("/TODAY", "{\"days\": [\"MONDAY\"]}")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
		verifyNoInteractions(service);
	}

	private static MockHttpServletRequestBuilder copy(String day, String body) {
		return post(PATH + day + "/copy").contentType(MediaType.APPLICATION_JSON).content(body);
	}

	@Test
	void theExercisesOfADayAreValidated() throws Exception {
		String ok = "{\"exercise\": \"WALKING\", \"level\": \"SLOW\", \"minutes\": 30}";
		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON).content("""
				{"meals": [], "exercises": [{}, {"exercise": "WALKING", "level": "SLOW", "minutes": 0},
				 {"exercise": "WALKING", "level": "SLOW", "minutes": 601}]}"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['exercises[0].exercise'].code").value("NotNull"))
				.andExpect(jsonPath("$.errors['exercises[0].level'].code").value("NotNull"))
				.andExpect(jsonPath("$.errors['exercises[0].minutes'].code").value("NotNull"))
				.andExpect(jsonPath("$.errors['exercises[1].minutes'].code").value("Min"))
				.andExpect(jsonPath("$.errors['exercises[2].minutes'].code").value("Max"));
		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON)
				.content("{\"meals\": [], \"exercises\": [" + String.join(",", Collections.nCopies(11, ok)) + "]}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.exercises.code").value("Size"));
		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON)
				.content("{\"meals\": [], \"exercises\": [" + ok.replace("WALKING", "FLYING") + "]}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("request.invalid"));
		verifyNoInteractions(service);
	}

	@Test
	void anInvalidDayOrBodyIs400() throws Exception {
		mockMvc.perform(put(PATH + "/TODAY").contentType(MediaType.APPLICATION_JSON).content("{\"meals\": []}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("request.invalid"));
		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.meals.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.exercises.code").value("NotNull"));
		String many = String.join(",", Collections.nCopies(31, "{\"foodId\": 1, \"amount\": 1}"));
		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON).content("""
				{"meals": [{"items": [{"foodId": 1, "amount": 0.09}, {"recipeId": 1, "servings": 0.09},
				 {"recipeId": 1, "servings": 100.01}, {"foodId": 1, "portion": {"name": "a", "quantity": 0}}]},
				 {"mealId": 1, "items": [%s]}]}
				""".formatted(many)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['meals[0].mealId'].code").value("NotNull"))
				.andExpect(jsonPath("$.errors['meals[0].items[0].amount'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['meals[0].items[1].servings'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['meals[0].items[2].servings'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['meals[0].items[3].portion.quantity'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['meals[1].items'].code").value("Size"));
		verifyNoInteractions(service);
	}
}
