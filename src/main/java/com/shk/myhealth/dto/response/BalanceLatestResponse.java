package com.shk.myhealth.dto.response;

import java.time.LocalDate;

import com.shk.myhealth.entity.GoalType;

/**
 * The last complete week, and the target for the current goal.
 *
 * @param goal     the current one; {@code null} without one
 * @param target   {@code null} when it can't be calculated
 * @param noTarget why there is no target; {@code null} when there is one
 */
public record BalanceLatestResponse(BalanceWeekResponse week, CurrentGoal goal, Target target, NoTarget noTarget) {

	/** {@code TOO_FAST}: the weight changes faster than the health limit, so the real burned calories aren't reliable. */
	public enum NoTarget {
		NO_GOAL, GOAL_STARTS_LATER, NOT_ENOUGH_DATA, TOO_FAST
	}

	/**
	 * @param gramsPerWeek {@code null} to maintain
	 * @param countsFrom   the Monday of its first complete week
	 */
	public record CurrentGoal(GoalType type, Integer gramsPerWeek, int targetKcal, LocalDate countsFrom) {
	}

	/**
	 * The target for the same goal, from the real burned calories of the week.
	 *
	 * @param suggested            it is different enough from the current one to suggest it
	 * @param differenceKcal       targetKcal - the current one
	 * @param minTargetKcal        the lowest target the user can choose
	 * @param limited              a limit changed the target, so the speed will be another one
	 * @param expectedGramsPerWeek the change in weight to expect with it: negative = lose, positive = gain
	 */
	public record Target(boolean suggested, int targetKcal, int differenceKcal, int minTargetKcal, boolean limited,
			int expectedGramsPerWeek) {
	}
}
