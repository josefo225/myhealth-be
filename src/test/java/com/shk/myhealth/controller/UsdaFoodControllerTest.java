package com.shk.myhealth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.client.usda.UsdaException;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.dto.response.UsdaFoodResponse;
import com.shk.myhealth.dto.response.UsdaFoodResponse.SavedFood;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.UsdaFoodService;

class UsdaFoodControllerTest {

	private static final String PATH = "/api/v1/usda-foods";
	private static final FoodResponse SAVED = new FoodResponse(1L, "Banana", null, null, null, null, List.of(), null,
			true, 0);

	private UsdaFoodService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(UsdaFoodService.class);
		mockMvc = ControllerTestSupport.mockMvc(new UsdaFoodController(service));
	}

	@Test
	void searchReturnsAPage() throws Exception {
		UsdaFoodResponse food = new UsdaFoodResponse(7L, "Banana, raw", "SR Legacy",
				new Nutrients(new BigDecimal("89"), BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO), new SavedFood(3L, false));
		when(service.search("banana", 0)).thenReturn(new PageImpl<>(List.of(food), PageRequest.of(0, 20), 45));

		mockMvc.perform(get(PATH).param("query", "banana"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].fdcId").value(7))
				.andExpect(jsonPath("$.content[0].per100.kcal").value(89))
				.andExpect(jsonPath("$.content[0].savedFood.active").value(false))
				.andExpect(jsonPath("$.page.totalElements").value(45));
	}

	@Test
	void anInvalidSearchIs400() throws Exception {
		mockMvc.perform(get(PATH)).andExpect(status().isBadRequest());
		mockMvc.perform(get(PATH).param("query", "a")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
		mockMvc.perform(get(PATH).param("query", "banana").param("page", "-1")).andExpect(status().isBadRequest());
		verifyNoInteractions(service);
	}

	@Test
	void saveReturns201WithOrWithoutAName() throws Exception {
		when(service.save(7L, "Plátano")).thenReturn(SAVED);
		when(service.save(7L, null)).thenReturn(SAVED);

		mockMvc.perform(post(PATH + "/7/save").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \" Plátano \"}"))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(1));
		mockMvc.perform(post(PATH + "/7/save").contentType(MediaType.APPLICATION_JSON).content("{\"name\": \" \"}"))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(1));
	}

	@Test
	void theUsdasErrorsHaveTheirCode() throws Exception {
		when(service.save(7L, null)).thenThrow(new UsdaException("usda.limit", ""))
				.thenThrow(new ResourceNotFoundException("Usda", 7L));

		mockMvc.perform(post(PATH + "/7/save").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("usda.limit"));
		mockMvc.perform(post(PATH + "/7/save").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("usda.notFound"));
	}
}
