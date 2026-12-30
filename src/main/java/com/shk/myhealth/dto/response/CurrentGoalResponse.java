package com.shk.myhealth.dto.response;

import java.time.LocalDate;

import com.shk.myhealth.entity.GoalType;

/**
 * The current goal.
 *
 * @param minTargetKcal the lowest safe calories for the user's sex
 * @param belowLimit    the target is below it (the sex was corrected later): ask for a new one
 */
public record CurrentGoalResponse(
		Long id,
		GoalType type,
		Integer gramsPerWeek,
		int targetKcal,
		LocalDate startDate,
		int minTargetKcal,
		boolean belowLimit) {
}
