package com.shk.myhealth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.shk.myhealth.dto.request.StrengthOrderRequest;
import com.shk.myhealth.dto.request.StrengthSessionExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthSetsRequest;
import com.shk.myhealth.dto.response.StrengthExerciseResponse;
import com.shk.myhealth.dto.response.StrengthSessionResponse;
import com.shk.myhealth.dto.response.StrengthSessionSummaryResponse;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.entity.StrengthSessionExercise;
import com.shk.myhealth.entity.StrengthSet;
import com.shk.myhealth.service.StrengthSessionService;

class StrengthSessionControllerTest {

	private static final String PATH = "/api/v1/strength-sessions";
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final String SETS = PATH + "/2026-01-05/exercises/10/sets";
	private static final StrengthExerciseResponse BENCH = new StrengthExerciseResponse(StrengthExercise.BENCH_PRESS);
	private static final StrengthSet SET = new StrengthSet(new BigDecimal("60"), 8, null, false, true);

	private StrengthSessionService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(StrengthSessionService.class);
		mockMvc = ControllerTestSupport.mockMvc(new StrengthSessionController(service));
		when(service.get(DATE)).thenReturn(new StrengthSessionResponse(DATE, new BigDecimal("480"),
				List.of(new StrengthSessionResponse.SessionExercise(10L, BENCH, List.of(SET), new BigDecimal("480"), SET,
						null, 1)), 4));
	}

	@Test
	void theListHasPages() throws Exception {
		when(service.list(PageRequest.of(0, 5))).thenReturn(new PageImpl<>(
				List.of(new StrengthSessionSummaryResponse(DATE, List.of(BENCH), 1, new BigDecimal("480")))));

		mockMvc.perform(get(PATH + "?size=5")).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].date").value("2026-01-05"))
				.andExpect(jsonPath("$.content[0].exercises[0].exercise").value("BENCH_PRESS"))
				.andExpect(jsonPath("$.content[0].doneSets").value(1));
	}

	@Test
	void createdIs201AndRepeatedIs200() throws Exception {
		when(service.create(DATE, LocalDate.of(2025, 12, 29))).thenReturn(true);

		mockMvc.perform(put(PATH + "/2026-01-05?copyFrom=2025-12-29")).andExpect(status().isCreated())
				.andExpect(jsonPath("$.version").value(4))
				.andExpect(jsonPath("$.exercises[0].sets[0].warmUp").value(false));
		mockMvc.perform(put(PATH + "/2026-01-05")).andExpect(status().isOk());
		verify(service).create(DATE, null);
	}

	@Test
	void theExercisesOfTheSession() throws Exception {
		when(service.addExercise(DATE, new StrengthSessionExerciseCreateRequest(null, 7L))).thenReturn(true);

		send(post(PATH + "/2026-01-05/exercises"), "{\"ownExerciseId\": 7}").andExpect(status().isCreated());
		send(post(PATH + "/2026-01-05/exercises"), "{\"exercise\": \"BENCH_PRESS\"}").andExpect(status().isOk());
		send(put(PATH + "/2026-01-05/order"), "{\"exerciseIds\": [11, 10]}").andExpect(status().isOk());
		mockMvc.perform(delete(PATH + "/2026-01-05/exercises/10?version=1")).andExpect(status().isOk());
		mockMvc.perform(delete(PATH + "/2026-01-05?version=4")).andExpect(status().isNoContent());

		verify(service).changeOrder(DATE, new StrengthOrderRequest(List.of(11L, 10L)));
		verify(service).deleteExercise(DATE, 10L, 1);
		verify(service).delete(DATE, 4);
	}

	@Test
	void saveSets() throws Exception {
		send(put(SETS), """
				{"sets": [{"kilos": 60, "repetitions": 8, "warmUp": false, "done": true}], "version": 1}""")
				.andExpect(status().isOk()).andExpect(jsonPath("$.exercises[0].best.kilos").value(60));

		verify(service).saveSets(DATE, 10L, new StrengthSetsRequest(List.of(SET), 1L));
	}

	@Test
	void invalidSetsAre400() throws Exception {
		send(put(SETS), """
				{"sets": [{"kilos": 500.01, "repetitions": 201, "seconds": 3601, "warmUp": false, "done": true},
				          {"kilos": -1, "repetitions": 0, "seconds": 0, "warmUp": false, "done": true}]}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['sets[0].kilos'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['sets[0].repetitions'].code").value("Max"))
				.andExpect(jsonPath("$.errors['sets[0].seconds'].code").value("Max"))
				.andExpect(jsonPath("$.errors['sets[1].kilos'].code").value("PositiveOrZero"))
				.andExpect(jsonPath("$.errors['sets[1].repetitions'].code").value("Min"))
				.andExpect(jsonPath("$.errors['sets[1].seconds'].code").value("Min"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"));
		String set = "{\"repetitions\": 8, \"warmUp\": false, \"done\": true}";
		send(put(SETS), "{\"sets\": [" + (set + ",").repeat(20) + set + "], \"version\": 1}")
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.sets.code").value("Size"));
		// A set always says whether it is done and a warm-up.
		send(put(SETS), "{\"sets\": [{\"repetitions\": 8, \"done\": true}], \"version\": 1}")
				.andExpect(status().isBadRequest());

		verify(service, never()).saveSets(any(), any(), any());
	}

	@Test
	void anOldVersionIs409() throws Exception {
		doThrow(new ObjectOptimisticLockingFailureException(StrengthSessionExercise.class, 10L)).when(service)
				.saveSets(eq(DATE), eq(10L), any());

		send(put(SETS), "{\"sets\": [], \"version\": 0}").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("conflict.version")).andExpect(jsonPath("$.args.id").value(10));
	}

	private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
		return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
	}
}
