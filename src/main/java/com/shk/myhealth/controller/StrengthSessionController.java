package com.shk.myhealth.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.StrengthOrderRequest;
import com.shk.myhealth.dto.request.StrengthSessionExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthSetsRequest;
import com.shk.myhealth.dto.response.StrengthSessionResponse;
import com.shk.myhealth.dto.response.StrengthSessionSummaryResponse;
import com.shk.myhealth.service.StrengthSessionService;

import jakarta.validation.Valid;

/** One session per day. Like in {@link DayController}, every change answers with the complete session, as it is now. */
@RestController
@RequestMapping("/api/v1/strength-sessions")
public class StrengthSessionController {

	private final StrengthSessionService strengthSessionService;

	public StrengthSessionController(StrengthSessionService strengthSessionService) {
		this.strengthSessionService = strengthSessionService;
	}

	/** Always newest first: {@code sort} isn't used. */
	@GetMapping
	PagedModel<StrengthSessionSummaryResponse> list(Pageable pageable) {
		return new PagedModel<>(strengthSessionService.list(pageable));
	}

	@GetMapping("/{date}")
	StrengthSessionResponse get(@PathVariable LocalDate date) {
		return strengthSessionService.get(date);
	}

	/** Creates it, empty or as a copy. Repeating it changes nothing. */
	@PutMapping("/{date}")
	ResponseEntity<StrengthSessionResponse> create(@PathVariable LocalDate date,
			@RequestParam(required = false) LocalDate copyFrom) {
		return answer(strengthSessionService.create(date, copyFrom), date);
	}

	@DeleteMapping("/{date}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@PathVariable LocalDate date, @RequestParam Long version) {
		strengthSessionService.delete(date, version);
	}

	/** Repeating it changes nothing: an exercise is only once in a session. */
	@PostMapping("/{date}/exercises")
	ResponseEntity<StrengthSessionResponse> addExercise(@PathVariable LocalDate date,
			@Valid @RequestBody StrengthSessionExerciseCreateRequest request) {
		return answer(strengthSessionService.addExercise(date, request), date);
	}

	@PutMapping("/{date}/exercises/{id}/sets")
	StrengthSessionResponse saveSets(@PathVariable LocalDate date, @PathVariable Long id,
			@Valid @RequestBody StrengthSetsRequest request) {
		strengthSessionService.saveSets(date, id, request);
		return strengthSessionService.get(date);
	}

	@PutMapping("/{date}/order")
	StrengthSessionResponse changeOrder(@PathVariable LocalDate date,
			@Valid @RequestBody StrengthOrderRequest request) {
		strengthSessionService.changeOrder(date, request);
		return strengthSessionService.get(date);
	}

	@DeleteMapping("/{date}/exercises/{id}")
	StrengthSessionResponse deleteExercise(@PathVariable LocalDate date, @PathVariable Long id,
			@RequestParam Long version) {
		strengthSessionService.deleteExercise(date, id, version);
		return strengthSessionService.get(date);
	}

	private ResponseEntity<StrengthSessionResponse> answer(boolean created, LocalDate date) {
		return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK).body(strengthSessionService.get(date));
	}
}
