package com.shk.myhealth.dto.request;

import java.time.LocalDate;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.GoalType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code POST /api/v1/goals}.
 *
 * @param gramsPerWeek optional, only to lose or gain
 * @param targetKcal   the lowest one depends on the user, so the service checks it
 * @param startDate    today, on the user's device
 */
public record GoalCreateRequest(
		@NotNull GoalType type,
		@Min(Limits.MIN_GRAMS_PER_WEEK) @Max(Limits.MAX_GRAMS_PER_WEEK) Integer gramsPerWeek,
		@NotNull @Max(Limits.MAX_TARGET_KCAL) Integer targetKcal,
		@NotNull LocalDate startDate) {
}
