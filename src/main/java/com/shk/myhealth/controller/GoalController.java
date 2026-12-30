package com.shk.myhealth.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.GoalCreateRequest;
import com.shk.myhealth.dto.response.CurrentGoalResponse;
import com.shk.myhealth.dto.response.GoalResponse;
import com.shk.myhealth.dto.response.GoalSuggestionResponse;
import com.shk.myhealth.entity.GoalType;
import com.shk.myhealth.service.GoalService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Goals are never edited or deleted: a change is a new one that starts today. */
@RestController
@RequestMapping("/api/v1/goals")
public class GoalController {

	private final GoalService goalService;

	public GoalController(GoalService goalService) {
		this.goalService = goalService;
	}

	@GetMapping
	PagedModel<GoalResponse> list(
			@SortDefault(sort = "startDate", direction = Sort.Direction.DESC) Pageable pageable) {
		return new PagedModel<>(goalService.list(pageable));
	}

	@GetMapping("/current")
	CurrentGoalResponse current() {
		return goalService.current();
	}

	/** Calculates a target; saves nothing. */
	@GetMapping("/suggestion")
	GoalSuggestionResponse suggest(@RequestParam GoalType type,
			@RequestParam(required = false) @Min(Limits.MIN_GRAMS_PER_WEEK) @Max(Limits.MAX_GRAMS_PER_WEEK)
			Integer gramsPerWeek) {
		return goalService.suggest(type, gramsPerWeek);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	GoalResponse create(@Valid @RequestBody GoalCreateRequest request) {
		return goalService.create(request);
	}
}
