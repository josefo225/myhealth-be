package com.shk.myhealth.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.shk.myhealth.dto.request.DayAnswerRequest;
import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayItemCreateRequest;
import com.shk.myhealth.dto.request.PlanItemRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.DayItem;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.DayService;

class DayControllerTest {

	private static final LocalDate DATE = LocalDate.of(2026, 1, 6);
	private static final String PATH = "/api/v1/days/2026-01-06";
	private static final Nutrients VALUES = new Nutrients(new BigDecimal("120"), BigDecimal.ONE, BigDecimal.ONE,
			BigDecimal.ONE);

	private DayService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(DayService.class);
		mockMvc = ControllerTestSupport.mockMvc(new DayController(service));
		when(service.get(DATE)).thenReturn(new DayResponse(DATE, ActivityLevel.LIGHT_MOVEMENT, false,
				List.of(), VALUES, List.of(), null, false, new DayResponse.Watch(650, 2)));
	}

	@Test
	void openingIsCreatedOnlyTheFirstTime() throws Exception {
		when(service.open(DATE)).thenReturn(true, false);

		mockMvc.perform(put(PATH)).andExpect(status().isCreated())
				.andExpect(jsonPath("$.date").value("2026-01-06"))
				.andExpect(jsonPath("$.recorded").value(false))
				.andExpect(jsonPath("$.total.kcal").value(120));
		mockMvc.perform(put(PATH)).andExpect(status().isOk()).andExpect(jsonPath("$.date").value("2026-01-06"));
	}

	@Test
	void aDayNeverOpenedIs404() throws Exception {
		when(service.get(DATE)).thenThrow(new ResourceNotFoundException("Day", DATE));

		mockMvc.perform(get(PATH)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("day.notFound"))
				.andExpect(jsonPath("$.args.id").value("2026-01-06"));
	}

	@Test
	void everyChangeAnswersWithTheDay() throws Exception {
		send(put(PATH + "/items/3"), "{\"status\": \"CONFIRMED\", \"portion\": {\"name\": \"1 slice\", \"quantity\": 2}, \"version\": 4}")
				.andExpect(status().isOk()).andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).answer(DATE, 3L, new DayAnswerRequest(RecordStatus.CONFIRMED, null,
				new IngredientPortion("1 slice", new BigDecimal("2")), null, 4L));

		send(patch(PATH + "/items"), "{\"status\": \"SKIPPED\", \"items\": [{\"id\": 3, \"version\": 4}]}")
				.andExpect(status().isOk()).andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).answerAll(DATE, new DayAnswersRequest(RecordStatus.SKIPPED,
				List.of(new DayAnswersRequest.ItemVersion(3L, 4L))));

		send(post(PATH + "/items"), "{\"mealId\": 1, \"item\": {\"recipeId\": 7, \"servings\": 0.5}}")
				.andExpect(status().isCreated()).andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).add(DATE,
				new DayItemCreateRequest(1L, new PlanItemRequest(null, null, null, 7L, new BigDecimal("0.5"))));

		mockMvc.perform(delete(PATH + "/items/3?version=4")).andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).delete(DATE, 3L, 4L);

		mockMvc.perform(post(PATH + "/copy-plan")).andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).copyPlan(DATE);
	}

	@Test
	void theWatchIsSavedAndDeleted() throws Exception {
		send(put(PATH + "/watch"), "{\"activeKcal\": 650, \"version\": 1}").andExpect(status().isOk())
				.andExpect(jsonPath("$.watch.activeKcal").value(650)).andExpect(jsonPath("$.watch.version").value(2));
		verify(service).saveWatch(DATE, 650, 1L);

		mockMvc.perform(delete(PATH + "/watch?version=2")).andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).saveWatch(DATE, null, 2L);
	}

	@Test
	void anInvalidWatchIs400() throws Exception {
		send(put(PATH + "/watch"), "{\"activeKcal\": 10001}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.activeKcal.code").value("Max"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"));
		send(put(PATH + "/watch"), "{\"version\": 0}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.activeKcal.code").value("NotNull"));
		mockMvc.perform(delete(PATH + "/watch")).andExpect(status().isBadRequest());
		verifyNoInteractions(service);
	}

	@Test
	void aConflictHasTheItem() throws Exception {
		doThrow(new ObjectOptimisticLockingFailureException(DayItem.class, 3L)).when(service).delete(DATE, 3L, 4L);

		mockMvc.perform(delete(PATH + "/items/3?version=4")).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("conflict.version")).andExpect(jsonPath("$.args.id").value(3));
	}

	@Test
	void anInvalidRequestIs400() throws Exception {
		mockMvc.perform(put("/api/v1/days/2026-02-30")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
		mockMvc.perform(delete(PATH + "/items/3")).andExpect(status().isBadRequest());
		send(put(PATH + "/items/3"), "{\"status\": \"DONE\", \"version\": 1}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
		send(put(PATH + "/items/3"), "{\"amount\": 0.09, \"servings\": 100.01, \"portion\": {\"name\": \"a\", \"quantity\": 0}}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.status.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.amount.code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors.servings.code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['portion.quantity'].code").value("DecimalMin"));
		send(patch(PATH + "/items"), "{\"status\": \"CONFIRMED\", \"items\": []}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.items.code").value("NotEmpty"));
		send(patch(PATH + "/items"), "{\"status\": \"CONFIRMED\", \"items\": [{\"id\": 1}]}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['items[0].version'].code").value("NotNull"));
		send(post(PATH + "/items"), "{\"item\": {\"recipeId\": 1, \"servings\": 0.09}}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.mealId.code").value("NotNull"))
				.andExpect(jsonPath("$.errors['item.servings'].code").value("DecimalMin"));
		verifyNoInteractions(service);
	}

	private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
		return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
	}
}
