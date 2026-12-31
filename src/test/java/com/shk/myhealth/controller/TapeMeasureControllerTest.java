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

import com.shk.myhealth.dto.request.TapeMeasureCreateRequest;
import com.shk.myhealth.dto.request.TapeMeasureUpdateRequest;
import com.shk.myhealth.dto.response.TapeMeasureResponse;
import com.shk.myhealth.entity.Measures;
import com.shk.myhealth.entity.TapeMeasure;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.TapeMeasureService;

class TapeMeasureControllerTest {

	private static final String PATH = "/api/v1/tape-measures";
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final Measures MEASURES = new Measures(null, null, null, new BigDecimal("85.5"), null, null, null, null,
			null, null, null, null, null);
	private static final TapeMeasureResponse RESPONSE = new TapeMeasureResponse(1L, DATE, MEASURES,
			new BigDecimal("0.87"), 0);
	private static final PageRequest NEWEST_FIRST = PageRequest.of(0, 20, Sort.by("date").descending());

	private TapeMeasureService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(TapeMeasureService.class);
		mockMvc = ControllerTestSupport.mockMvc(new TapeMeasureController(service));
	}

	@Test
	void listIsNewestFirstWithoutFilters() throws Exception {
		when(service.list(null, null, NEWEST_FIRST)).thenReturn(new PageImpl<>(List.of(RESPONSE), NEWEST_FIRST, 1));

		mockMvc.perform(get(PATH))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].date").value("2026-01-05"))
				.andExpect(jsonPath("$.content[0].measures.waistCm").value(85.5))
				.andExpect(jsonPath("$.content[0].waistHipRatio").value(0.87))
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
		when(service.get(2L)).thenThrow(new ResourceNotFoundException("TapeMeasure", 2L));

		mockMvc.perform(get(PATH + "/1")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
		mockMvc.perform(get(PATH + "/2"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("tapeMeasure.notFound"));
	}

	@Test
	void createReturns201() throws Exception {
		when(service.create(new TapeMeasureCreateRequest(DATE, MEASURES))).thenReturn(RESPONSE);

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\": \"2026-01-05\", \"measures\": {\"waistCm\": 85.5}}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(1));
	}

	@Test
	void updateWithAnOldVersionIs409() throws Exception {
		when(service.update(eq(1L), any(TapeMeasureUpdateRequest.class)))
				.thenThrow(new ObjectOptimisticLockingFailureException(TapeMeasure.class, 1L));

		mockMvc.perform(put(PATH + "/1").contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\": \"2026-01-05\", \"measures\": {\"waistCm\": 85.5}, \"version\": 0}"))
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
				.andExpect(jsonPath("$.errors.measures.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\": \"2026-01-05\", \"measures\": {\"neckCm\": 9.9, \"hipsCm\": 300.1, \"leftCalfCm\": 40.55}}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['measures.neckCm'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['measures.hipsCm'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['measures.leftCalfCm'].code").value("Digits"));
		verifyNoInteractions(service);
	}
}
