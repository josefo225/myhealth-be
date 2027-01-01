package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;

import com.shk.myhealth.dto.response.BalanceWeekResponse.Missing;
import com.shk.myhealth.dto.response.BalanceWeekResponse.Real;
import com.shk.myhealth.dto.response.BalanceWeekResponse.Result;
import com.shk.myhealth.dto.response.BalanceWeekResponse.Status;
import com.shk.myhealth.entity.Goal;
import com.shk.myhealth.entity.GoalType;

/** The change in weight of some weeks, and its result against the goal. Only numbers: no database and no user. */
final class WeekResultCalculator {

	/** A result uses these calendar weeks at most, and it is the one of the last. */
	static final int WEEKS = 4;
	private static final int MIN_COUNTED_DAYS = 5;
	private static final int MAX_TOLERANCE = 150;

	private WeekResultCalculator() {
	}

	/**
	 * @param eatenKcal the average of the days that count; {@code null} without them
	 * @param kilos     the average of the weights recorded that week; {@code null} without them
	 */
	record Week(LocalDate monday, int countedDays, BigDecimal eatenKcal, BigDecimal kilos) {

		boolean hasData() {
			return kilos != null && countedDays >= MIN_COUNTED_DAYS;
		}
	}

	/**
	 * What the change in weight says that the user burned. It doesn't depend on the goal.
	 *
	 * @param weeks oldest first; the ones without enough data are left out, but the last one needs it
	 * @return {@code null} without enough data
	 */
	static Real real(List<Week> weeks) {
		List<Week> used = weeks.stream().filter(Week::hasData).toList();
		if (!weeks.getLast().hasData() || used.size() < 2) {
			return null;
		}
		Week first = used.getFirst();
		Week last = used.getLast();
		// The average weight belongs to the middle of its week, so the time between two is always complete weeks.
		int gramsPerWeek = last.kilos().subtract(first.kilos()).multiply(BigDecimal.valueOf(1000))
				.divide(BigDecimal.valueOf(ChronoUnit.WEEKS.between(first.monday(), last.monday())), MathContext.DECIMAL128)
				.setScale(0, RoundingMode.HALF_UP).intValueExact();
		// Each week has the same importance, whatever its days.
		BigDecimal eaten = used.stream().map(Week::eatenKcal).reduce(BigDecimal.ZERO, BigDecimal::add)
				.divide(BigDecimal.valueOf(used.size()), MathContext.DECIMAL128);
		return new Real(gramsPerWeek, CalorieCalculator.rounded(eaten),
				CalorieCalculator.rounded(CalorieCalculator.realBurned(eaten, gramsPerWeek)),
				used.stream().map(Week::monday).toList());
	}

	/**
	 * The result of the last of the weeks against the goal it had.
	 *
	 * @param weeks oldest first
	 * @param goals by their start date
	 */
	static Result result(List<Week> weeks, boolean inProgress, NavigableMap<LocalDate, Goal> goals) {
		Week week = weeks.getLast();
		LocalDate sunday = week.monday().plusDays(6);
		Goal goal = goals.floorEntry(sunday) == null ? null : goals.floorEntry(sunday).getValue();
		LocalDate countsFrom = goal == null ? null : countsFrom(goals, sunday);
		List<Missing> missing = new ArrayList<>();
		if (inProgress) {
			missing.add(Missing.IN_PROGRESS);
		}
		if (goal == null) {
			missing.add(Missing.NO_GOAL);
		} else if (countsFrom.isAfter(week.monday())) {
			missing.add(Missing.NEW_GOAL);
		}
		Real real = null;
		if (missing.isEmpty()) {
			if (week.kilos() == null) {
				missing.add(Missing.NO_WEIGHTS);
			}
			if (week.countedDays() < MIN_COUNTED_DAYS) {
				missing.add(Missing.FEW_DAYS);
			}
			List<Week> ofGoal = weeks.stream().filter(other -> !other.monday().isBefore(countsFrom)).toList();
			if (ofGoal.subList(0, ofGoal.size() - 1).stream().noneMatch(Week::hasData)) {
				missing.add(Missing.MORE_WEEKS);
			}
			real = real(ofGoal);
		}
		return new Result(real == null ? Status.NOT_ENOUGH_DATA
				: status(goal.getType(), goal.getGramsPerWeek(), real.gramsPerWeek()), missing,
				goal == null ? null : goal.getType(), goal == null ? null : goal.getGramsPerWeek(), countsFrom,
				real == null ? null : real.gramsPerWeek(), real == null ? List.of() : real.weeks());
	}

	/**
	 * The first complete week with the type and the speed of the goal of that day. A goal that only changes the
	 * calories continues the one before.
	 */
	static LocalDate countsFrom(NavigableMap<LocalDate, Goal> goals, LocalDate date) {
		LocalDate start = null;
		Goal goal = goals.floorEntry(date).getValue();
		for (Goal before : goals.headMap(date, true).descendingMap().values()) {
			if (before.getType() != goal.getType() || !Objects.equals(before.getGramsPerWeek(), goal.getGramsPerWeek())) {
				break;
			}
			start = before.getStartDate();
		}
		return start.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
	}

	/**
	 * On track is up to half of the speed away from it, and up to 150 g, both included. Going in the opposite direction
	 * of the goal is slower than it.
	 *
	 * @param speed  {@code null} to maintain
	 * @param actual negative = the weight goes down
	 */
	static Status status(GoalType type, Integer speed, int actual) {
		if (type == GoalType.MAINTAIN) {
			if (Math.abs(actual) <= MAX_TOLERANCE) {
				return Status.ON_TRACK;
			}
			return actual < 0 ? Status.LOSING : Status.GAINING;
		}
		int difference = (type == GoalType.LOSE ? -actual : actual) - speed;
		if (2 * Math.abs(difference) <= Math.min(speed, 2 * MAX_TOLERANCE)) {
			return Status.ON_TRACK;
		}
		return difference < 0 ? Status.SLOWER : Status.FASTER;
	}
}
