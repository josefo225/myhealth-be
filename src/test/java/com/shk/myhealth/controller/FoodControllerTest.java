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
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.request.FoodActiveRequest;
import com.shk.myhealth.dto.request.FoodCreateRequest;
import com.shk.myhealth.dto.request.FoodUpdateRequest;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.FoodService;

class FoodControllerTest {

	private static final String PATH = "/api/v1/foods";
	private static final String BODY = """
			{"name": "Bread", "unit": "G", "amount": 30, "nutrients": {"kcal": 120, "proteinGrams": 3, "carbsGrams": 20.5,
			 "fatGrams": 2.5}, "portions": [{"name": "1 slice", "amount": 30}], "version": 2}
			""";
	private static final Nutrients LABEL = new Nutrients(new BigDecimal("120"), new BigDecimal("3"),
			new BigDecimal("20.5"), new BigDecimal("2.5"));
	private static final List<Portion> PORTIONS = List.of(new Portion("1 slice", new BigDecimal("30")));
	private static final FoodResponse RESPONSE = new FoodResponse(1L, "Bread", FoodUnit.G, new BigDecimal("30"), LABEL,
			LABEL, PORTIONS, new FoodResponse.UsdaSource(7L, "Bread, white"), true, 2);
	private static final PageRequest BY_NAME = PageRequest.of(0, 20, Sort.by("name"));

	private FoodService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(FoodService.class);
		mockMvc = ControllerTestSupport.mockMvc(new FoodController(service));
	}

	@Test
	void listIsByNameWithoutTheHiddenOnes() throws Exception {
		when(service.list(true, null, BY_NAME)).thenReturn(new PageImpl<>(List.of(RESPONSE), BY_NAME, 1));

		mockMvc.perform(get(PATH))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].name").value("Bread"))
				.andExpect(jsonPath("$.content[0].unit").value("G"))
				.andExpect(jsonPath("$.content[0].nutrients.carbsGrams").value(20.5))
				.andExpect(jsonPath("$.content[0].per100.kcal").value(120))
				.andExpect(jsonPath("$.content[0].portions[0].name").value("1 slice"))
				.andExpect(jsonPath("$.content[0].usda.fdcId").value(7))
				.andExpect(jsonPath("$.page.totalElements").value(1));
	}

	@Test
	void listPassesTheFilters() throws Exception {
		when(service.list(false, "bread", BY_NAME)).thenReturn(new PageImpl<>(List.of(), BY_NAME, 0));

		mockMvc.perform(get(PATH).param("active", "false").param("name", "bread")).andExpect(status().isOk());

		verify(service).list(false, "bread", BY_NAME);
	}

	@Test
	void anUnknownFoodIs404() throws Exception {
		when(service.get(2L)).thenThrow(new ResourceNotFoundException("Food", 2L));

		mockMvc.perform(get(PATH + "/2")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("food.notFound"));
	}

	@Test
	void createReturns201OrTheBrokenRule() throws Exception {
		when(service.create(new FoodCreateRequest("Bread", FoodUnit.G, new BigDecimal("30"), LABEL, PORTIONS)))
				.thenReturn(RESPONSE)
				.thenThrow(new BusinessRuleException("food.nameTaken", "", Map.of("id", 1L, "active", false)));

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(1));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("food.nameTaken"))
				.andExpect(jsonPath("$.args.active").value(false));
	}

	@Test
	void updateAndHide() throws Exception {
		when(service.update(eq(1L), any(FoodUpdateRequest.class))).thenReturn(RESPONSE);
		when(service.changeActive(1L, new FoodActiveRequest(false, 2L))).thenReturn(RESPONSE);

		mockMvc.perform(put(PATH + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isOk());
		mockMvc.perform(patch(PATH + "/1/active").contentType(MediaType.APPLICATION_JSON)
				.content("{\"active\": false, \"version\": 2}")).andExpect(status().isOk());
		mockMvc.perform(patch(PATH + "/1/active").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.active.code").value("NotNull"));
	}

	@Test
	void anInvalidBodyIs400WithTheErrorOfEachField() throws Exception {
		mockMvc.perform(put(PATH + "/1").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \" \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.name.code").value("NotBlank"))
				.andExpect(jsonPath("$.errors.unit.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.amount.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.nutrients.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.portions.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "%s", "unit": "G", "amount": 0.99, "nutrients": {"kcal": -1, "proteinGrams": 1.234, "carbsGrams": 1},
				 "portions": [{"name": "", "amount": 0.09}, {"name": "%s", "amount": 5000.01}]}
				""".formatted("x".repeat(201), "x".repeat(101))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.name.code").value("Size"))
				.andExpect(jsonPath("$.errors.amount.code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['nutrients.kcal'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['nutrients.proteinGrams'].code").value("Digits"))
				.andExpect(jsonPath("$.errors['nutrients.fatGrams'].code").value("NotNull"))
				.andExpect(jsonPath("$.errors['portions[0].name'].code").value("NotBlank"))
				.andExpect(jsonPath("$.errors['portions[0].amount'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['portions[1].name'].code").value("Size"))
				.andExpect(jsonPath("$.errors['portions[1].amount'].code").value("DecimalMax"));
		verifyNoInteractions(service);
	}
}
