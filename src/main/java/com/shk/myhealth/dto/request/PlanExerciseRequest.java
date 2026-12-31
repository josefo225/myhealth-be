package com.shk.myhealth.dto.request;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.Exercise;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** @param level the name of one of the exercise's levels */
public record PlanExerciseRequest(
		@NotNull Exercise exercise,
		@NotNull String level,
		@NotNull @Min(1) @Max(Limits.MAX_EXERCISE_MINUTES) Integer minutes) {
}
