package com.shk.myhealth.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.response.BalanceDayResponse;
import com.shk.myhealth.dto.response.BalanceLatestResponse;
import com.shk.myhealth.dto.response.BalanceWeekDetailResponse;
import com.shk.myhealth.dto.response.BalanceWeekResponse;
import com.shk.myhealth.entity.GoalType;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.service.BalanceService;

class BalanceControllerTest {

	private static final LocalDate MONDAY = LocalDate.of(2026, 1, 5);
	private static final LocalDate TODAY = LocalDate.of(2026, 1, 14);
	private static final BalanceDayResponse.Eaten EATEN = new BalanceDayResponse.Eaten(2000, BigDecimal.ONE,
			BigDecimal.TEN, BigDecimal.ONE);
	private static final BalanceDayResponse DAY = new BalanceDayResponse(MONDAY, true, List.of(), 0, 0, EATEN, 1900,
			new BalanceDayResponse.Burned(2910, 1719, 859, 332, null), -910);
	private static final BalanceWeekResponse WEEK = new BalanceWeekResponse(MONDAY, MONDAY.plusDays(6), false, 5, 5,
			EATEN, 2910, -910, 1900, false, new BigDecimal("80.50"), 2,
			new BalanceWeekResponse.Result(BalanceWeekResponse.Status.SLOWER, List.of(), GoalType.LOSE, 500, MONDAY,
					-240, List.of(MONDAY.minusWeeks(1), MONDAY)),
			new BalanceWeekResponse.Real(-240, 2000, 2264, List.of(MONDAY.minusWeeks(1), MONDAY)));

	private BalanceService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(BalanceService.class);
		mockMvc = ControllerTestSupport.mockMvc(new BalanceController(service));
	}

	@Test
	void theBalanceOfADay() throws Exception {
		when(service.day(MONDAY, TODAY)).thenReturn(DAY);

		mockMvc.perform(get("/api/v1/balance/days/2026-01-05?today=2026-01-14")).andExpect(status().isOk())
				.andExpect(jsonPath("$.date").value("2026-01-05"))
				.andExpect(jsonPath("$.eaten.kcal").value(2000))
				.andExpect(jsonPath("$.burned.movementKcal").value(859))
				.andExpect(jsonPath("$.differenceKcal").value(-910));
	}

	@Test
	void theWeeksArePaged() throws Exception {
		when(service.weeks(TODAY, PageRequest.of(1, 5))).thenReturn(
				new PageImpl<>(List.of(WEEK), PageRequest.of(1, 5), 6));

		mockMvc.perform(get("/api/v1/balance/weeks?today=2026-01-14&page=1&size=5")).andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].monday").value("2026-01-05"))
				.andExpect(jsonPath("$.content[0].kilos").value(80.5))
				.andExpect(jsonPath("$.page.totalElements").value(6));
	}

	@Test
	void aWeekHasItsDays() throws Exception {
		when(service.week(MONDAY, TODAY)).thenReturn(new BalanceWeekDetailResponse(WEEK, List.of(DAY)));

		mockMvc.perform(get("/api/v1/balance/weeks/2026-01-05?today=2026-01-14")).andExpect(status().isOk())
				.andExpect(jsonPath("$.week.countedDays").value(5)).andExpect(jsonPath("$.days[0].counts").value(true));
	}

	@Test
	void theLastCompleteWeekHasTheResultAndTheTarget() throws Exception {
		when(service.latest(TODAY)).thenReturn(new BalanceLatestResponse(WEEK,
				new BalanceLatestResponse.CurrentGoal(GoalType.LOSE, 500, 1900, MONDAY),
				new BalanceLatestResponse.Target(true, 1710, -190, 1590, false, -500), null));

		mockMvc.perform(get("/api/v1/balance/latest?today=2026-01-14")).andExpect(status().isOk())
				.andExpect(jsonPath("$.week.result.status").value("SLOWER"))
				.andExpect(jsonPath("$.week.result.weeks[1]").value("2026-01-05"))
				.andExpect(jsonPath("$.week.real.burnedKcal").value(2264))
				.andExpect(jsonPath("$.goal.countsFrom").value("2026-01-05"))
				.andExpect(jsonPath("$.target.targetKcal").value(1710));
	}

	@Test
	void aBrokenRuleIs422() throws Exception {
		when(service.week(TODAY, TODAY)).thenThrow(
				new BusinessRuleException("balance.notMonday", "A week starts on Monday", Map.of("monday", MONDAY)));

		mockMvc.perform(get("/api/v1/balance/weeks/2026-01-14?today=2026-01-14"))
				.andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("balance.notMonday"))
				.andExpect(jsonPath("$.args.monday").value("2026-01-05"));
	}

	@Test
	void todayIsRequired() throws Exception {
		for (String path : List.of("days/2026-01-05", "weeks", "weeks/2026-01-05", "latest",
				"days/2026-02-30?today=2026-01-14")) {
			mockMvc.perform(get("/api/v1/balance/" + path)).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("request.invalid"));
		}
		verifyNoInteractions(service);
	}
}
