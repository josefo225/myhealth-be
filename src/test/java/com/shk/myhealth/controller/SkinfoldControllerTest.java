package com.shk.myhealth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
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
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.request.SkinfoldCreateRequest;
import com.shk.myhealth.dto.request.SkinfoldUpdateRequest;
import com.shk.myhealth.dto.response.SkinfoldResponse;
import com.shk.myhealth.dto.response.SkinfoldResult;
import com.shk.myhealth.entity.Folds;
import com.shk.myhealth.entity.Skinfold;
import com.shk.myhealth.entity.SkinfoldMethod;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.SkinfoldService;

class SkinfoldControllerTest {

	private static final String PATH = "/api/v1/skinfolds";
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final Folds FOLDS = new Folds(new BigDecimal("10.5"), null, null, null, null, null, null);
	private static final SkinfoldResponse RESPONSE = new SkinfoldResponse(1L, DATE, FOLDS,
			List.of(new SkinfoldResult(SkinfoldMethod.JACKSON_POLLOCK_3, new BigDecimal("17.9"), new BigDecimal("82.1"),
					null, null, true, false)),
			null, null, 0);
	private static final PageRequest NEWEST_FIRST = PageRequest.of(0, 20, Sort.by("date").descending());

	private SkinfoldService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(SkinfoldService.class);
		mockMvc = ControllerTestSupport.mockMvc(new SkinfoldController(service));
	}

	@Test
	void listIsNewestFirstWithoutFilters() throws Exception {
		when(service.list(null, null, NEWEST_FIRST)).thenReturn(new PageImpl<>(List.of(RESPONSE), NEWEST_FIRST, 1));

		mockMvc.perform(get(PATH))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].date").value("2026-01-05"))
				.andExpect(jsonPath("$.content[0].folds.chestMm").value(10.5))
				.andExpect(jsonPath("$.content[0].results[0].method").value("JACKSON_POLLOCK_3"))
				.andExpect(jsonPath("$.content[0].results[0].fatPercent").value(17.9))
				.andExpect(jsonPath("$.content[0].results[0].outsideStudyAge").value(true))
				.andExpect(jsonPath("$.page.totalElements").value(1));
	}

	@Test
	void listPassesTheDates() throws Exception {
		when(service.list(DATE, DATE.plusDays(7), NEWEST_FIRST)).thenReturn(new PageImpl<>(List.of(), NEWEST_FIRST, 0));

		mockMvc.perform(get(PATH).param("from", "2026-01-05").param("to", "2026-01-12")).andExpect(status().isOk());

		verify(service).list(DATE, DATE.plusDays(7), NEWEST_FIRST);
	}

	@Test
	void getReturnsItOr404() throws Exception {
		when(service.get(1L)).thenReturn(RESPONSE);
		when(service.get(2L)).thenThrow(new ResourceNotFoundException("Skinfold", 2L));

		mockMvc.perform(get(PATH + "/1")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
		mockMvc.perform(get(PATH + "/2"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("skinfold.notFound"));
	}

	@Test
	void createReturns201() throws Exception {
		when(service.create(new SkinfoldCreateRequest(DATE, FOLDS))).thenReturn(RESPONSE);

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\": \"2026-01-05\", \"folds\": {\"chestMm\": 10.5}}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(1));
	}

	@Test
	void updateWithAnOldVersionIs409() throws Exception {
		when(service.update(eq(1L), any(SkinfoldUpdateRequest.class)))
				.thenThrow(new ObjectOptimisticLockingFailureException(Skinfold.class, 1L));

		mockMvc.perform(put(PATH + "/1").contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\": \"2026-01-05\", \"folds\": {\"chestMm\": 10.5}, \"version\": 0}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("conflict.version"));
	}

	@Test
	void deleteReturns204() throws Exception {
		mockMvc.perform(delete(PATH + "/1")).andExpect(status().isNoContent());

		verify(service).delete(1L);
	}

	@Test
	void anInvalidBodyIs400WithTheErrorOfEachField() throws Exception {
		mockMvc.perform(put(PATH + "/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.date.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.folds.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\": \"2026-01-05\", \"folds\": {\"chestMm\": 0.9, \"axillaMm\": 100.1, \"thighMm\": 10.55}}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['folds.chestMm'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['folds.axillaMm'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['folds.thighMm'].code").value("Digits"));
		verifyNoInteractions(service);
	}
}
