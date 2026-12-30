package com.shk.myhealth.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.request.GoalCreateRequest;
import com.shk.myhealth.dto.response.CurrentGoalResponse;
import com.shk.myhealth.dto.response.GoalResponse;
import com.shk.myhealth.dto.response.GoalSuggestionResponse;
import com.shk.myhealth.entity.GoalType;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.GoalService;

class GoalControllerTest {

	private static final String PATH = "/api/v1/goals";
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final GoalResponse RESPONSE = new GoalResponse(1L, GoalType.MAINTAIN, null, 2590, DATE);

	private GoalService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(GoalService.class);
		mockMvc = ControllerTestSupport.mockMvc(new GoalController(service));
	}

	@Test
	void listIsNewestFirst() throws Exception {
		PageRequest expected = PageRequest.of(0, 20, Sort.by("startDate").descending());
		when(service.list(expected)).thenReturn(new PageImpl<>(List.of(RESPONSE), expected, 1));

		mockMvc.perform(get(PATH))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].type").value("MAINTAIN"))
				.andExpect(jsonPath("$.content[0].gramsPerWeek").value(nullValue()))
				.andExpect(jsonPath("$.content[0].startDate").value("2026-01-05"))
				.andExpect(jsonPath("$.page.totalElements").value(1));
	}

	@Test
	void currentReturnsTheGoalOr404() throws Exception {
		when(service.current()).thenReturn(new CurrentGoalResponse(1L, GoalType.LOSE, 250, 1300, DATE, 1500, true))
				.thenThrow(new ResourceNotFoundException("Goal", UUID.randomUUID()));

		mockMvc.perform(get(PATH + "/current"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.targetKcal").value(1300))
				.andExpect(jsonPath("$.minTargetKcal").value(1500))
				.andExpect(jsonPath("$.belowLimit").value(true));
		mockMvc.perform(get(PATH + "/current"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("goal.notFound"));
	}

	@Test
	void suggestionReturnsTheTarget() throws Exception {
		when(service.suggest(GoalType.LOSE, 500)).thenReturn(new GoalSuggestionResponse(GoalType.LOSE, 500, 1700, 1200,
				1200, true, -450, new BigDecimal("60.00"), DATE));

		mockMvc.perform(get(PATH + "/suggestion").param("type", "LOSE").param("gramsPerWeek", "500"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.burnedKcal").value(1700))
				.andExpect(jsonPath("$.targetKcal").value(1200))
				.andExpect(jsonPath("$.limited").value(true))
				.andExpect(jsonPath("$.expectedGramsPerWeek").value(-450))
				.andExpect(jsonPath("$.weightDate").value("2026-01-05"));
	}

	@Test
	void anInvalidSuggestionIs400() throws Exception {
		for (String query : List.of("", "?type=FLY", "?type=LOSE&gramsPerWeek=49", "?type=LOSE&gramsPerWeek=901",
				"?type=LOSE&gramsPerWeek=x")) {
			mockMvc.perform(get(PATH + "/suggestion" + query))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("request.invalid"));
		}
		verifyNoInteractions(service);
	}

	@Test
	void createReturns201() throws Exception {
		when(service.create(new GoalCreateRequest(GoalType.MAINTAIN, null, 2590, DATE))).thenReturn(RESPONSE);

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"type\": \"MAINTAIN\", \"targetKcal\": 2590, \"startDate\": \"2026-01-05\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(1));
	}

	@Test
	void aTargetBelowTheLimitIs422() throws Exception {
		when(service.create(new GoalCreateRequest(GoalType.LOSE, 250, 1300, DATE)))
				.thenThrow(new BusinessRuleException("goal.targetTooLow", "Too low", Map.of("min", 1500)));

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(
				"{\"type\": \"LOSE\", \"gramsPerWeek\": 250, \"targetKcal\": 1300, \"startDate\": \"2026-01-05\"}"))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.code").value("goal.targetTooLow"))
				.andExpect(jsonPath("$.args.min").value(1500));
	}

	@Test
	void anInvalidBodyIs400WithTheErrorOfEachField() throws Exception {
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
				.content("{\"gramsPerWeek\": 901, \"targetKcal\": 6001}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.type.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.gramsPerWeek.code").value("Max"))
				.andExpect(jsonPath("$.errors.targetKcal.code").value("Max"))
				.andExpect(jsonPath("$.errors.startDate.code").value("NotNull"));
		verifyNoInteractions(service);
	}
}
