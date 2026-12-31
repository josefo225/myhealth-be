package com.shk.myhealth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.dto.request.RecipeActiveRequest;
import com.shk.myhealth.dto.request.RecipeCreateRequest;
import com.shk.myhealth.dto.request.RecipeUpdateRequest;
import com.shk.myhealth.dto.response.RecipeResponse;
import com.shk.myhealth.dto.response.RecipeSummaryResponse;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.RecipeService;

class RecipeControllerTest {

	private static final String PATH = "/api/v1/recipes";
	private static final String BODY = """
			{"name": "Toast", "servings": 2, "ingredients": [{"foodId": 5, "portion": {"name": "1 slice", "quantity": 2}},
			 {"foodId": 6, "amount": 10}], "version": 2}
			""";
	private static final IngredientPortion TWO_SLICES = new IngredientPortion("1 slice", new BigDecimal("2"));
	private static final Nutrients VALUES = new Nutrients(new BigDecimal("120"), new BigDecimal("3"),
			new BigDecimal("20.5"), new BigDecimal("2.5"));
	private static final RecipeResponse RESPONSE = new RecipeResponse(1L, "Toast", 2,
			List.of(new RecipeResponse.Ingredient(new RecipeResponse.IngredientFood(5L, "Bread", FoodUnit.G, false),
					new BigDecimal("60"), TWO_SLICES, VALUES)),
			VALUES, VALUES, true, 2);
	private static final PageRequest BY_NAME = PageRequest.of(0, 20, Sort.by("name"));

	private RecipeService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(RecipeService.class);
		mockMvc = ControllerTestSupport.mockMvc(new RecipeController(service));
	}

	@Test
	void listIsByNameWithoutTheHiddenOnesOrTheIngredients() throws Exception {
		when(service.list(true, null, BY_NAME)).thenReturn(
				new PageImpl<>(List.of(new RecipeSummaryResponse(1L, "Toast", 2, VALUES, true, 2)), BY_NAME, 1));

		mockMvc.perform(get(PATH))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].name").value("Toast"))
				.andExpect(jsonPath("$.content[0].perServing.kcal").value(120))
				.andExpect(jsonPath("$.content[0].ingredients").doesNotExist())
				.andExpect(jsonPath("$.page.totalElements").value(1));
	}

	@Test
	void listPassesTheFilters() throws Exception {
		when(service.list(false, "toast", BY_NAME)).thenReturn(new PageImpl<>(List.of(), BY_NAME, 0));

		mockMvc.perform(get(PATH).param("active", "false").param("name", "toast")).andExpect(status().isOk());

		verify(service).list(false, "toast", BY_NAME);
	}

	@Test
	void getReturnsTheIngredientsOr404() throws Exception {
		when(service.get(1L)).thenReturn(RESPONSE);
		when(service.get(2L)).thenThrow(new ResourceNotFoundException("Recipe", 2L));

		mockMvc.perform(get(PATH + "/1")).andExpect(status().isOk())
				.andExpect(jsonPath("$.ingredients[0].food.name").value("Bread"))
				.andExpect(jsonPath("$.ingredients[0].food.active").value(false))
				.andExpect(jsonPath("$.ingredients[0].amount").value(60))
				.andExpect(jsonPath("$.ingredients[0].portion.quantity").value(2))
				.andExpect(jsonPath("$.total.kcal").value(120));
		mockMvc.perform(get(PATH + "/2")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("recipe.notFound"));
	}

	@Test
	void createReturns201OrTheBrokenRule() throws Exception {
		when(service.create(new RecipeCreateRequest("Toast", 2, List.of(new IngredientRequest(5L, null, TWO_SLICES),
				new IngredientRequest(6L, BigDecimal.TEN, null)))))
				.thenReturn(RESPONSE)
				.thenThrow(new BusinessRuleException("food.unknown", "", Map.of("foodId", 5L)));

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(1));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("food.unknown"))
				.andExpect(jsonPath("$.args.foodId").value(5));
	}

	@Test
	void updateAndHide() throws Exception {
		when(service.update(eq(1L), any(RecipeUpdateRequest.class))).thenReturn(RESPONSE);
		when(service.changeActive(1L, new RecipeActiveRequest(false, 2L))).thenReturn(RESPONSE);

		mockMvc.perform(put(PATH + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isOk());
		mockMvc.perform(patch(PATH + "/1/active").contentType(MediaType.APPLICATION_JSON)
				.content("{\"active\": false, \"version\": 2}")).andExpect(status().isOk());
	}

	@Test
	void anInvalidBodyIs400WithTheErrorOfEachField() throws Exception {
		mockMvc.perform(put(PATH + "/1").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \" \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.name.code").value("NotBlank"))
				.andExpect(jsonPath("$.errors.servings.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.ingredients.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "%s", "servings": 101, "ingredients": [{"amount": 0.09}, {"foodId": 1, "amount": 5000.01},
				 {"foodId": 1, "portion": {"name": " ", "quantity": 0.09}}, {"foodId": 1, "portion": {"name": "a", "quantity": 100.1}},
				 {"foodId": 1, "portion": {"name": "a"}}]}
				""".formatted("x".repeat(201))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.name.code").value("Size"))
				.andExpect(jsonPath("$.errors.servings.code").value("Max"))
				.andExpect(jsonPath("$.errors['ingredients[0].foodId'].code").value("NotNull"))
				.andExpect(jsonPath("$.errors['ingredients[0].amount'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['ingredients[1].amount'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['ingredients[2].portion.name'].code").value("NotBlank"))
				.andExpect(jsonPath("$.errors['ingredients[2].portion.quantity'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['ingredients[3].portion.quantity'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['ingredients[4].portion.quantity'].code").value("NotNull"));
		for (int ingredients : new int[] { 0, 51 }) {
			String many = String.join(",", Collections.nCopies(ingredients, "{\"foodId\": 1, \"amount\": 1}"));
			mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\": \"A\", \"servings\": 0, \"ingredients\": [" + many + "]}"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.errors.servings.code").value("Min"))
					.andExpect(jsonPath("$.errors.ingredients.code").value("Size"));
		}
		verifyNoInteractions(service);
	}
}
