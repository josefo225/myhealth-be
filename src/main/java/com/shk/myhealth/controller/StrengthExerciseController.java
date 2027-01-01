package com.shk.myhealth.controller;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.StrengthExerciseActiveRequest;
import com.shk.myhealth.dto.request.StrengthExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthExerciseUpdateRequest;
import com.shk.myhealth.dto.response.OwnStrengthExerciseResponse;
import com.shk.myhealth.dto.response.StrengthExerciseListResponse;
import com.shk.myhealth.dto.response.StrengthHistoryResponse;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.service.StrengthExerciseService;
import com.shk.myhealth.service.StrengthSessionService;

import jakarta.validation.Valid;

/** The fixed ones are the same for every user. Only the user's own ones have an id and can change. */
@RestController
@RequestMapping("/api/v1/strength-exercises")
public class StrengthExerciseController {

	private final StrengthExerciseService strengthExerciseService;
	private final StrengthSessionService strengthSessionService;

	public StrengthExerciseController(StrengthExerciseService strengthExerciseService,
			StrengthSessionService strengthSessionService) {
		this.strengthExerciseService = strengthExerciseService;
		this.strengthSessionService = strengthSessionService;
	}

	@GetMapping
	StrengthExerciseListResponse list() {
		return strengthExerciseService.list();
	}

	/** Of a fixed exercise or an own one, since a day. */
	@GetMapping("/history")
	StrengthHistoryResponse history(@RequestParam(required = false) StrengthExercise exercise,
			@RequestParam(required = false) Long ownExerciseId, @RequestParam LocalDate from) {
		return strengthSessionService.history(exercise, ownExerciseId, from);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	OwnStrengthExerciseResponse create(@Valid @RequestBody StrengthExerciseCreateRequest request) {
		return strengthExerciseService.create(request);
	}

	@PutMapping("/{id}")
	OwnStrengthExerciseResponse update(@PathVariable Long id,
			@Valid @RequestBody StrengthExerciseUpdateRequest request) {
		return strengthExerciseService.update(id, request);
	}

	@PatchMapping("/{id}/active")
	OwnStrengthExerciseResponse changeActive(@PathVariable Long id,
			@Valid @RequestBody StrengthExerciseActiveRequest request) {
		return strengthExerciseService.changeActive(id, request);
	}
}
