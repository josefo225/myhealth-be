package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.shk.myhealth.entity.GoalType;

/**
 * The averages per day of a week. The ones that have no days are {@code null}.
 *
 * @param inProgress     it is the current week
 * @param countedDays    the days that {@code eaten} uses
 * @param burnedDays     the days that {@code burnedKcal} and {@code differenceKcal} use: the ones that count and have
 *                       a weight
 * @param differenceKcal eaten - burned, both of the same days
 * @param targetKcal     of the days that count, or of the seven when none does; {@code null} without a goal
 * @param targetChanged  the target wasn't the same all the week
 * @param kilos          of the weights recorded that week
 * @param weights        how many they are
 * @param result         the change in weight against the goal of the week
 * @param real           what the change in weight says that the user burned; {@code null} without enough data
 */
public record BalanceWeekResponse(LocalDate monday, LocalDate sunday, boolean inProgress, int countedDays,
		int burnedDays, BalanceDayResponse.Eaten eaten, Integer burnedKcal, Integer differenceKcal, Integer targetKcal,
		boolean targetChanged, BigDecimal kilos, int weights, Result result, Real real) {

	/** To maintain, {@code LOSING} and {@code GAINING} instead of {@code SLOWER} and {@code FASTER}. */
	public enum Status {
		ON_TRACK, SLOWER, FASTER, LOSING, GAINING, NOT_ENOUGH_DATA
	}

	/** Why there isn't enough data. */
	public enum Missing {
		IN_PROGRESS, NO_GOAL, NEW_GOAL, NO_WEIGHTS, FEW_DAYS, MORE_WEEKS
	}

	/**
	 * @param missing          empty when there is a result
	 * @param goalType         of the goal of the week; {@code null} without one
	 * @param goalGramsPerWeek without a sign; {@code null} to maintain
	 * @param countsFrom       the Monday of the first complete week of that goal; {@code null} without one
	 * @param gramsPerWeek     the real change: negative = lose, positive = gain
	 * @param weeks            the Mondays of the weeks it uses, oldest first
	 */
	public record Result(Status status, List<Missing> missing, GoalType goalType, Integer goalGramsPerWeek,
			LocalDate countsFrom, Integer gramsPerWeek, List<LocalDate> weeks) {
	}

	/**
	 * It doesn't depend on the goal, so its weeks can be others than the ones of the result.
	 *
	 * @param gramsPerWeek negative = lose, positive = gain
	 * @param eatenKcal    the average of the averages of the weeks
	 * @param weeks        the Mondays of the weeks it uses, oldest first
	 */
	public record Real(int gramsPerWeek, int eatenKcal, int burnedKcal, List<LocalDate> weeks) {
	}
}
