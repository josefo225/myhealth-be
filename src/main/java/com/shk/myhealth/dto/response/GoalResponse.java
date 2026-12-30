package com.shk.myhealth.dto.response;

import java.time.LocalDate;

import com.shk.myhealth.entity.GoalType;

/** @param gramsPerWeek {@code null} when the goal is to maintain */
public record GoalResponse(
		Long id,
		GoalType type,
		Integer gramsPerWeek,
		int targetKcal,
		LocalDate startDate) {
}
