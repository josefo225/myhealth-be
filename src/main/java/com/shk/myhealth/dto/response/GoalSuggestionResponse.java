package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.shk.myhealth.entity.GoalType;

/**
 * A suggested daily calorie target. Nothing is saved.
 *
 * @param gramsPerWeek         the speed that was asked; {@code null} to maintain
 * @param burnedKcal           resting and daily movement, without exercise
 * @param minTargetKcal        the lowest target the user can choose
 * @param limited              a limit changed the suggestion, so the speed will be another one
 * @param expectedGramsPerWeek the change in weight to expect: negative = lose, positive = gain
 * @param weightDate           the day of the weight used in the calculation
 */
public record GoalSuggestionResponse(
		GoalType type,
		Integer gramsPerWeek,
		int burnedKcal,
		int targetKcal,
		int minTargetKcal,
		boolean limited,
		int expectedGramsPerWeek,
		BigDecimal kilos,
		LocalDate weightDate) {
}
