package com.shk.myhealth.controller;

import java.time.DayOfWeek;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.PlanCopyRequest;
import com.shk.myhealth.dto.request.PlanDayRequest;
import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.dto.response.PlanResponse;
import com.shk.myhealth.service.PlanService;

import jakarta.validation.Valid;

/** The weekly plan: one per user, so its address has no id. */
@RestController
@RequestMapping("/api/v1/plan")
public class PlanController {

	private final PlanService planService;

	public PlanController(PlanService planService) {
		this.planService = planService;
	}

	@GetMapping
	PlanResponse get() {
		return planService.get();
	}

	/** Copies the saved day to other ones, which are replaced. */
	@PostMapping("/{day}/copy")
	PlanResponse copy(@PathVariable DayOfWeek day, @Valid @RequestBody PlanCopyRequest request) {
		planService.copy(day, request.days());
		// Never inside the copy: its session could mix the days it read with ones saved meanwhile.
		return planService.get();
	}

	@PutMapping("/{day}")
	PlanDayResponse save(@PathVariable DayOfWeek day, @Valid @RequestBody PlanDayRequest request) {
		return planService.save(day, request);
	}
}
