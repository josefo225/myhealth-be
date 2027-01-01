package com.shk.myhealth.dto.request;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.Exercise;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code POST /api/v1/days/{date}/exercises}: an exercise that wasn't planned.
 *
 * @param level the name of one of the exercise's levels
 * @param kcal  optional: without it, they are estimated
 */
public record DayExerciseCreateRequest(
		@NotNull Exercise exercise,
		@NotNull String level,
		@NotNull @Min(1) @Max(Limits.MAX_EXERCISE_MINUTES) Integer minutes,
		@Min(1) @Max(Limits.MAX_EXERCISE_KCAL) Integer kcal) {
}
