package com.shk.myhealth.controller;

import java.time.DayOfWeek;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

	@PutMapping("/{day}")
	PlanDayResponse save(@PathVariable DayOfWeek day, @Valid @RequestBody PlanDayRequest request) {
		return planService.save(day, request);
	}
}
