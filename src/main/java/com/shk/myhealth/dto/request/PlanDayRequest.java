package com.shk.myhealth.dto.request;

import java.util.List;

import com.shk.myhealth.config.Limits;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PUT /api/v1/plan/{day}}: the complete day.
 *
 * @param meals   a meal that isn't here stays empty
 * @param version the one that was read; {@code null} when the day was never saved
 */
public record PlanDayRequest(
		@NotNull List<@NotNull @Valid PlanMealRequest> meals,
		@NotNull @Size(max = Limits.MAX_PLAN_EXERCISES) List<@NotNull @Valid PlanExerciseRequest> exercises,
		Long version) {

	public record PlanMealRequest(
			@NotNull Long mealId,
			@NotNull @Size(max = Limits.MAX_MEAL_ITEMS) List<@NotNull @Valid PlanItemRequest> items) {
	}
}
