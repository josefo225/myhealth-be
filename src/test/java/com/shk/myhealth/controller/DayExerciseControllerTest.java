package com.shk.myhealth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayExerciseAnswerRequest;
import com.shk.myhealth.dto.request.DayExerciseCreateRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.service.DayExerciseService;
import com.shk.myhealth.service.DayService;

class DayExerciseControllerTest {

	private static final LocalDate DATE = LocalDate.of(2026, 1, 6);
	private static final String PATH = "/api/v1/days/2026-01-06/exercises";

	private DayExerciseService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(DayExerciseService.class);
		DayService dayService = mock(DayService.class);
		mockMvc = ControllerTestSupport.mockMvc(new DayExerciseController(service, dayService));
		when(dayService.get(DATE)).thenReturn(new DayResponse(DATE, ActivityLevel.LIGHT_MOVEMENT, true, List.of(),
				new Nutrients(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO),
				List.of(new DayResponse.DayExercise(3L, RecordStatus.CONFIRMED, Exercise.RUNNING, "KMH_10", 30, 45, 498, false,
						5)), 498, false, new DayResponse.Watch(null, 0)));
	}

	@Test
	void everyChangeAnswersWithTheDay() throws Exception {
		send(put(PATH + "/3"), "{\"status\": \"CONFIRMED\", \"minutes\": 45, \"kcal\": 400, \"version\": 4}")
				.andExpect(status().isOk()).andExpect(jsonPath("$.exercises[0].plannedMinutes").value(30))
				.andExpect(jsonPath("$.exercises[0].kcalTyped").value(false))
				.andExpect(jsonPath("$.exerciseKcal").value(498));
		verify(service).answer(DATE, 3L, new DayExerciseAnswerRequest(RecordStatus.CONFIRMED, 45, 400, null, 4L));

		send(patch(PATH), "{\"status\": \"SKIPPED\", \"items\": [{\"id\": 3, \"version\": 4}]}")
				.andExpect(status().isOk()).andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).answerAll(DATE, new DayAnswersRequest(RecordStatus.SKIPPED,
				List.of(new DayAnswersRequest.ItemVersion(3L, 4L))));

		send(post(PATH), "{\"exercise\": \"YOGA\", \"level\": \"HATHA\", \"minutes\": 60}")
				.andExpect(status().isCreated()).andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).add(DATE, new DayExerciseCreateRequest(Exercise.YOGA, "HATHA", 60, null));

		mockMvc.perform(delete(PATH + "/3?version=4")).andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-01-06"));
		verify(service).delete(DATE, 3L, 4L);
	}

	@Test
	void anInvalidRequestIs400() throws Exception {
		send(put(PATH + "/3"), "{\"minutes\": 601, \"kcal\": 5001}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.status.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.minutes.code").value("Max"))
				.andExpect(jsonPath("$.errors.kcal.code").value("Max"));
		send(post(PATH), "{\"minutes\": 0, \"kcal\": 0}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.exercise.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.level.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.minutes.code").value("Min"))
				.andExpect(jsonPath("$.errors.kcal.code").value("Min"));
		send(post(PATH), "{\"exercise\": \"FLYING\", \"level\": \"FAST\", \"minutes\": 1}")
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("request.invalid"));
		mockMvc.perform(delete(PATH + "/3")).andExpect(status().isBadRequest());
		verifyNoInteractions(service);
	}

	private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
		return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
	}
}
