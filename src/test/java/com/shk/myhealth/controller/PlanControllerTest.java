package com.shk.myhealth.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.request.PlanDayRequest;
import com.shk.myhealth.dto.request.PlanDayRequest.PlanMealRequest;
import com.shk.myhealth.dto.request.PlanItemRequest;
import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.dto.response.PlanResponse;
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
			VALUES, null);

	private PlanService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(PlanService.class);
		mockMvc = ControllerTestSupport.mockMvc(new PlanController(service));
	}

	@Test
	void getReturnsTheWeek() throws Exception {
		when(service.get()).thenReturn(new PlanResponse(List.of(MONDAY)));

		mockMvc.perform(get(PATH)).andExpect(status().isOk())
				.andExpect(jsonPath("$.days[0].day").value("MONDAY"))
				.andExpect(jsonPath("$.days[0].version").value(nullValue()))
				.andExpect(jsonPath("$.days[0].total.kcal").value(120))
				.andExpect(jsonPath("$.days[0].meals[0].name").value("BREAKFAST"))
				.andExpect(jsonPath("$.days[0].meals[0].items[0].food").value(nullValue()))
				.andExpect(jsonPath("$.days[0].meals[0].items[0].recipe.name").value("Toast"))
				.andExpect(jsonPath("$.days[0].meals[0].items[0].servings").value(0.5));
	}

	@Test
	void saveReturnsTheDayOrTheConflict() throws Exception {
		PlanDayRequest request = new PlanDayRequest(List.of(new PlanMealRequest(1L, List.of(
				new PlanItemRequest(5L, null, new IngredientPortion("1 slice", new BigDecimal("2")), null, null),
				new PlanItemRequest(null, null, null, 7L, new BigDecimal("0.5"))))), null);
		when(service.save(DayOfWeek.MONDAY, request)).thenReturn(MONDAY)
				.thenThrow(new ObjectOptimisticLockingFailureException(PlanDay.class, DayOfWeek.MONDAY));
		String body = """
				{"meals": [{"mealId": 1, "items": [{"foodId": 5, "portion": {"name": "1 slice", "quantity": 2}},
				 {"recipeId": 7, "servings": 0.5}]}], "version": null}
				""";

		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk()).andExpect(jsonPath("$.day").value("MONDAY"));
		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("conflict.version"))
				.andExpect(jsonPath("$.args.id").value("MONDAY"));
	}

	@Test
	void anInvalidDayOrBodyIs400() throws Exception {
		mockMvc.perform(put(PATH + "/TODAY").contentType(MediaType.APPLICATION_JSON).content("{\"meals\": []}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("request.invalid"));
		mockMvc.perform(put(PATH + "/MONDAY").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.meals.code").value("NotNull"));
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
