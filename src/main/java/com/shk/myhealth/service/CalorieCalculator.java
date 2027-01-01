package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.GoalType;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Sex;

/** The calorie formulas. Only numbers: no database and no user. */
final class CalorieCalculator {

	/** Kcal a day for each gram a week: 7,700 kcal per kg of body weight, in 7 days. */
	private static final BigDecimal DAILY_KCAL_PER_WEEKLY_GRAM = new BigDecimal("1.1");

	private CalorieCalculator() {
	}

	/**
	 * @param limited              a limit changed the target
	 * @param expectedGramsPerWeek negative = lose, positive = gain
	 */
	record Suggestion(int targetKcal, boolean limited, int expectedGramsPerWeek) {
	}

	/** Kcal a day at rest: the Mifflin-St Jeor formula. */
	static BigDecimal resting(Profile profile, BigDecimal kilos, LocalDate today) {
		int age = Period.between(profile.getBirthDate(), today).getYears();
		return kilos.multiply(BigDecimal.TEN)
				.add(profile.getHeightCm().multiply(new BigDecimal("6.25")))
				.subtract(BigDecimal.valueOf(5L * age))
				.add(BigDecimal.valueOf(profile.getSex() == Sex.MALE ? 5 : -161));
	}

	/** Kcal burned in a day without exercise: resting and daily movement. */
	static BigDecimal burned(Profile profile, BigDecimal kilos, LocalDate today) {
		BigDecimal resting = resting(profile, kilos, today);
		return resting.add(movement(resting, profile.getActivityLevel()));
	}

	/** Kcal of the daily movement, without exercise. The factor of a level includes resting. */
	static BigDecimal movement(BigDecimal resting, ActivityLevel level) {
		return resting.multiply(level.getFactor().subtract(BigDecimal.ONE));
	}

	/** Kcal burned with an exercise, not rounded. Its MET includes resting, which is already in the day: so MET - 1. */
	static BigDecimal exercise(BigDecimal met, BigDecimal kilos, int minutes) {
		return met.subtract(BigDecimal.ONE).multiply(kilos).multiply(BigDecimal.valueOf(minutes))
				.divide(BigDecimal.valueOf(60), MathContext.DECIMAL64);
	}

	/** The Compendium's METs are for ages 19 to 59: outside them, the calories of an exercise are less reliable. */
	static boolean outsideStudyAge(Profile profile, LocalDate date) {
		int age = Period.between(profile.getBirthDate(), date).getYears();
		return age < Limits.MIN_COMPENDIUM_AGE || age > Limits.MAX_COMPENDIUM_AGE;
	}

	/** For the response. */
	static int rounded(BigDecimal kcal) {
		return kcal.setScale(0, RoundingMode.HALF_UP).intValueExact();
	}

	/** The lowest daily calories that are safe, whatever the user burns. */
	static int minTarget(Sex sex) {
		return sex == Sex.MALE ? Limits.MIN_TARGET_KCAL_MALE : Limits.MIN_TARGET_KCAL_FEMALE;
	}

	/**
	 * The target for a goal, rounded to 10 kcal and always inside the limits.
	 *
	 * @param gramsPerWeek {@code null} to maintain
	 */
	static Suggestion suggest(BigDecimal burned, GoalType type, Integer gramsPerWeek, Sex sex) {
		return suggest(burned, type, gramsPerWeek, minTarget(sex));
	}

	/** The same, with another lowest target. */
	static Suggestion suggest(BigDecimal burned, GoalType type, Integer gramsPerWeek, int minTarget) {
		int change = switch (type) {
			case LOSE -> -gramsPerWeek;
			case MAINTAIN -> 0;
			case GAIN -> gramsPerWeek;
		};
		int exact = roundTo10(burned.add(DAILY_KCAL_PER_WEEKLY_GRAM.multiply(BigDecimal.valueOf(change))));
		int target = Math.clamp(exact, minTarget, Limits.MAX_TARGET_KCAL);
		if (target == exact) {
			return new Suggestion(target, false, change);
		}
		int expected = roundTo10(BigDecimal.valueOf(target).subtract(burned)
				.divide(DAILY_KCAL_PER_WEEKLY_GRAM, 4, RoundingMode.HALF_UP));
		return new Suggestion(target, true, expected);
	}

	/** Kcal burned a day by someone who eats that and whose weight changes that much. */
	static BigDecimal realBurned(BigDecimal eaten, int gramsPerWeek) {
		return eaten.subtract(DAILY_KCAL_PER_WEEKLY_GRAM.multiply(BigDecimal.valueOf(gramsPerWeek)));
	}

	/** The lowest target a user can choose: the one for the fastest loss, inside the limits. */
	static int lowestTarget(BigDecimal burned, Sex sex) {
		return suggest(burned, GoalType.LOSE, Limits.MAX_GRAMS_PER_WEEK, sex).targetKcal();
	}

	private static int roundTo10(BigDecimal value) {
		return value.setScale(-1, RoundingMode.HALF_UP).intValueExact();
	}
}
