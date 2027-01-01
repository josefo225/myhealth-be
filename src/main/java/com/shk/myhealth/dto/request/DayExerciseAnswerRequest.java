package com.shk.myhealth.dto.request;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.RecordStatus;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PUT /api/v1/days/{date}/exercises/{id}}. All but the status and the version are only for
 * {@code CONFIRMED}, and what isn't sent stays as it is.
 *
 * @param status   {@code PENDING} takes the answer back
 * @param minutes  the first time, without them, the planned ones
 * @param kcal     typed by the user, instead of the estimate
 * @param estimate {@code true} goes back from the typed calories to the estimate
 */
public record DayExerciseAnswerRequest(
		@NotNull RecordStatus status,
		@Min(1) @Max(Limits.MAX_EXERCISE_MINUTES) Integer minutes,
		@Min(1) @Max(Limits.MAX_EXERCISE_KCAL) Integer kcal,
		Boolean estimate,
		@NotNull Long version) {
}
