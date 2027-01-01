package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What was eaten and burned in a day.
 *
 * @param counts           the day enters the averages of its week
 * @param notes            why it doesn't count, or why there are no burned calories
 * @param pendingFoods     planned foods and recipes without an answer
 * @param pendingExercises planned exercises without an answer
 * @param eaten            only what is confirmed; {@code null} when the day was never opened
 * @param targetKcal       of the goal the user had that day; {@code null} without a goal
 * @param burned           {@code null} when the day was never opened, or without a weight up to it
 * @param differenceKcal   eaten - burned: negative when the user ate less
 */
public record BalanceDayResponse(LocalDate date, boolean counts, List<Note> notes, int pendingFoods,
		int pendingExercises, Eaten eaten, Integer targetKcal, Burned burned, Integer differenceKcal) {

	/** All but {@code NO_WEIGHT} stop the day from counting. */
	public enum Note {
		FUTURE, IN_PROGRESS, NEVER_OPENED, NOTHING_CONFIRMED, FOODS_PENDING, EXERCISES_PENDING, NO_WEIGHT
	}

	public record Eaten(int kcal, BigDecimal proteinGrams, BigDecimal carbsGrams, BigDecimal fatGrams) {
	}

	/**
	 * Of the complete day. The parts always add up to {@code kcal}.
	 *
	 * @param movementKcal {@code null} with the watch's calories, which already include it
	 * @param exerciseKcal the same
	 * @param activeKcal   the watch's calories; {@code null} when they weren't typed
	 */
	public record Burned(int kcal, int restingKcal, Integer movementKcal, Integer exerciseKcal, Integer activeKcal) {
	}
}
