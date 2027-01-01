package com.shk.myhealth.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.response.BalanceDayResponse;
import com.shk.myhealth.dto.response.BalanceLatestResponse;
import com.shk.myhealth.dto.response.BalanceWeekDetailResponse;
import com.shk.myhealth.dto.response.BalanceWeekResponse;
import com.shk.myhealth.service.BalanceService;

/** What the user ate and burned. {@code today} is always the day of the user's device. */
@RestController
@RequestMapping("/api/v1/balance")
public class BalanceController {

	private final BalanceService balanceService;

	public BalanceController(BalanceService balanceService) {
		this.balanceService = balanceService;
	}

	/** Never opens the day. */
	@GetMapping("/days/{date}")
	BalanceDayResponse day(@PathVariable LocalDate date, @RequestParam LocalDate today) {
		return balanceService.day(date, today);
	}

	/** Always newest first: {@code sort} isn't used. */
	@GetMapping("/weeks")
	PagedModel<BalanceWeekResponse> weeks(@RequestParam LocalDate today, Pageable pageable) {
		return new PagedModel<>(balanceService.weeks(today, pageable));
	}

	@GetMapping("/weeks/{monday}")
	BalanceWeekDetailResponse week(@PathVariable LocalDate monday, @RequestParam LocalDate today) {
		return balanceService.week(monday, today);
	}

	/** Only calculates the target: the user accepts it with {@code POST /goals}. */
	@GetMapping("/latest")
	BalanceLatestResponse latest(@RequestParam LocalDate today) {
		return balanceService.latest(today);
	}
}
