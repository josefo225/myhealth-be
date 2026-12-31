package com.shk.myhealth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.response.ExerciseEstimateResponse;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.service.ExerciseService;

class ExerciseControllerTest {

	private static final String PATH = "/api/v1/exercises";
	private static final String ESTIMATE = PATH + "/estimate?exercise=RUNNING&level=KMH_10&date=2026-01-10&minutes=";
	private static final LocalDate DATE = LocalDate.of(2026, 1, 10);

	private ExerciseService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(ExerciseService.class);
		mockMvc = ControllerTestSupport.mockMvc(new ExerciseController(service));
	}

	@Test
	void listHasTheExercisesInOrderAndTheirSource() throws Exception {
		mockMvc.perform(get(PATH))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.source.name").value("2024 Adult Compendium of Physical Activities"))
				.andExpect(jsonPath("$.source.url").value("https://pacompendium.com/adult-compendium/"))
				.andExpect(jsonPath("$.exercises.length()").value(23))
				.andExpect(jsonPath("$.exercises[0].exercise").value("WALKING"))
				.andExpect(jsonPath("$.exercises[0].levels[0].name").value("SLOW"))
				.andExpect(jsonPath("$.exercises[0].levels[0].met").value(2.8))
				.andExpect(jsonPath("$.exercises[0].levels[0].code").value("17152"))
				.andExpect(jsonPath("$.exercises[3].levels[0].code").value("01010"))
				.andExpect(jsonPath("$.exercises[22].exercise").value("BOXING"));
	}

	@Test
	void estimateReturnsTheCaloriesOrTheBrokenRule() throws Exception {
		when(service.estimate(Exercise.RUNNING, "KMH_10", 30, DATE))
				.thenReturn(new ExerciseEstimateResponse(Exercise.RUNNING, "KMH_10", 30, DATE, 332, new BigDecimal("80.00"),
						LocalDate.of(2026, 1, 5), true))
				.thenThrow(new BusinessRuleException("exercise.weightMissing", "", Map.of("date", DATE)));

		mockMvc.perform(get(ESTIMATE + 30)).andExpect(status().isOk())
				.andExpect(jsonPath("$.exercise").value("RUNNING"))
				.andExpect(jsonPath("$.kcal").value(332))
				.andExpect(jsonPath("$.kilos").value(80))
				.andExpect(jsonPath("$.weightDate").value("2026-01-05"))
				.andExpect(jsonPath("$.outsideStudyAge").value(true));
		mockMvc.perform(get(ESTIMATE + 30)).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("exercise.weightMissing"))
				.andExpect(jsonPath("$.args.date").value("2026-01-10"));
	}

	@Test
	void anInvalidParameterIs400() throws Exception {
		for (String url : new String[] { ESTIMATE + 0, ESTIMATE + 601, ESTIMATE + 1.5, ESTIMATE,
				PATH + "/estimate?exercise=FLYING&level=SLOW&date=2026-01-10&minutes=30",
				PATH + "/estimate?exercise=WALKING&date=2026-01-10&minutes=30",
				PATH + "/estimate?exercise=WALKING&level=SLOW&date=2026-02-30&minutes=30",
				PATH + "/estimate?exercise=WALKING&level=SLOW&minutes=30" }) {
			mockMvc.perform(get(url)).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("request.invalid"));
		}
		verifyNoInteractions(service);
	}
}
