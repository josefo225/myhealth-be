package com.shk.myhealth.controller;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayExerciseAnswerRequest;
import com.shk.myhealth.dto.request.DayExerciseCreateRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.service.DayExerciseService;
import com.shk.myhealth.service.DayService;

import jakarta.validation.Valid;

/** The exercises of the daily record. Like in {@link DayController}, every change answers with the complete day. */
@RestController
@RequestMapping("/api/v1/days/{date}/exercises")
public class DayExerciseController {

	private final DayExerciseService dayExerciseService;
	private final DayService dayService;

	public DayExerciseController(DayExerciseService dayExerciseService, DayService dayService) {
		this.dayExerciseService = dayExerciseService;
		this.dayService = dayService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	DayResponse add(@PathVariable LocalDate date, @Valid @RequestBody DayExerciseCreateRequest request) {
		dayExerciseService.add(date, request);
		return dayService.get(date);
	}

	@PatchMapping
	DayResponse answerAll(@PathVariable LocalDate date, @Valid @RequestBody DayAnswersRequest request) {
		dayExerciseService.answerAll(date, request);
		return dayService.get(date);
	}

	@PutMapping("/{id}")
	DayResponse answer(@PathVariable LocalDate date, @PathVariable Long id,
			@Valid @RequestBody DayExerciseAnswerRequest request) {
		dayExerciseService.answer(date, id, request);
		return dayService.get(date);
	}

	@DeleteMapping("/{id}")
	DayResponse delete(@PathVariable LocalDate date, @PathVariable Long id, @RequestParam Long version) {
		dayExerciseService.delete(date, id, version);
		return dayService.get(date);
	}
}
