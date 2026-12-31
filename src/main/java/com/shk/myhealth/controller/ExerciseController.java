package com.shk.myhealth.controller;

import java.time.LocalDate;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.response.ExerciseEstimateResponse;
import com.shk.myhealth.dto.response.ExerciseListResponse;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.service.ExerciseService;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** The exercises, the same for every user, and the calories they burn. */
@RestController
@RequestMapping("/api/v1/exercises")
public class ExerciseController {

	private final ExerciseService exerciseService;

	public ExerciseController(ExerciseService exerciseService) {
		this.exerciseService = exerciseService;
	}

	@GetMapping
	ExerciseListResponse list() {
		return ExerciseListResponse.create();
	}

	/** Calculates the calories; saves nothing. */
	@GetMapping("/estimate")
	ExerciseEstimateResponse estimate(@RequestParam Exercise exercise, @RequestParam String level,
			@RequestParam @Min(1) @Max(Limits.MAX_EXERCISE_MINUTES) Integer minutes, @RequestParam LocalDate date) {
		return exerciseService.estimate(exercise, level, minutes, date);
	}
}
