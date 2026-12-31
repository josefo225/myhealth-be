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

import com.shk.myhealth.dto.request.WeightCreateRequest;
import com.shk.myhealth.dto.request.WeightUpdateRequest;
import com.shk.myhealth.dto.response.WeightResponse;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.WeightService;

class WeightControllerTest {

	private static final String PATH = "/api/v1/weights";
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final BigDecimal KILOS = new BigDecimal("80.50");
	private static final WeightResponse RESPONSE = new WeightResponse(1L, DATE, KILOS,
			new BigDecimal("26.3"), null, 0);
	private static final PageRequest NEWEST_FIRST = PageRequest.of(0, 20, Sort.by("date").descending());

	private WeightService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(WeightService.class);
		mockMvc = ControllerTestSupport.mockMvc(new WeightController(service));
	}

	@Test
	void listIsNewestFirstWithoutFilters() throws Exception {
		when(service.list(null, null, false, NEWEST_FIRST)).thenReturn(new PageImpl<>(List.of(RESPONSE), NEWEST_FIRST, 1));

		mockMvc.perform(get(PATH))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].id").value(1))
				.andExpect(jsonPath("$.content[0].date").value("2026-01-05"))
				.andExpect(jsonPath("$.content[0].kilos").value(80.5))
				.andExpect(jsonPath("$.content[0].bmi").value(26.3))
				.andExpect(jsonPath("$.page.totalElements").value(1));
	}

	@Test
	void listPassesTheFilters() throws Exception {
		when(service.list(DATE, DATE.plusDays(7), true, NEWEST_FIRST)).thenReturn(new PageImpl<>(List.of(), NEWEST_FIRST, 0));

		mockMvc.perform(get(PATH).param("from", "2026-01-05").param("to", "2026-01-12")
				.param("onlyWithComposition", "true"))
				.andExpect(status().isOk());

		verify(service).list(DATE, DATE.plusDays(7), true, NEWEST_FIRST);
	}

	@Test
	void anInvalidDateIs400() throws Exception {
		mockMvc.perform(get(PATH).param("from", "yesterday"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
	}

	@Test
	void getReturnsTheWeightOr404() throws Exception {
		when(service.get(1L)).thenReturn(RESPONSE);
		when(service.get(2L)).thenThrow(new ResourceNotFoundException("Weight", 2L));

		mockMvc.perform(get(PATH + "/1")).andExpect(status().isOk()).andExpect(jsonPath("$.kilos").value(80.5));
		mockMvc.perform(get(PATH + "/2"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("weight.notFound"))
				.andExpect(jsonPath("$.args.id").value(2));
	}

	@Test
	void createReturns201() throws Exception {
		when(service.create(new WeightCreateRequest(DATE, KILOS, null))).thenReturn(RESPONSE);

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\": \"2026-01-05\", \"kilos\": 80.50}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(1));
	}

	@Test
	void updateWithAnOldVersionIs409() throws Exception {
		when(service.update(eq(1L), any(WeightUpdateRequest.class)))
				.thenThrow(new ObjectOptimisticLockingFailureException(Weight.class, 1L));

		mockMvc.perform(put(PATH + "/1").contentType(MediaType.APPLICATION_JSON)
				.content("{\"date\": \"2026-01-05\", \"kilos\": 80.5, \"version\": 0}"))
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
		for (String[] invalid : new String[][] { { "29.99", "DecimalMin" }, { "300.01", "DecimalMax" },
				{ "80.555", "Digits" } }) {
			mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"kilos\": " + invalid[0] + "}"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("request.validation"))
					.andExpect(jsonPath("$.errors.kilos.code").value(invalid[1]))
					.andExpect(jsonPath("$.errors.date.code").value("NotNull"));
		}
		verifyNoInteractions(service);
	}

	@Test
	void theMachinesValuesAreCheckedToo() throws Exception {
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("""
				{"date": "2026-01-05", "kilos": 80.5, "composition": {"fatPercent": 76, "waterLiters": 0,
				 "visceralFatLevel": 61, "restingKcal": 499, "waistHipRatio": 2.01, "fatTrunkKilos": 1.234}}
				"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors['composition.machine'].code").value("NotNull"))
				.andExpect(jsonPath("$.errors['composition.fatPercent'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['composition.waterLiters'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['composition.visceralFatLevel'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['composition.restingKcal'].code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors['composition.waistHipRatio'].code").value("DecimalMax"))
				.andExpect(jsonPath("$.errors['composition.fatTrunkKilos'].code").value("Digits"));
		verifyNoInteractions(service);
	}
}
