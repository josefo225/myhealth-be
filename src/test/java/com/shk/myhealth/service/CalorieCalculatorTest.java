package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.GoalType;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.service.CalorieCalculator.Suggestion;

/** The expected numbers are calculated by hand. */
class CalorieCalculatorTest {

	private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
	private static final BigDecimal KILOS = new BigDecimal("80");
	/** The man of the examples below. */
	private static final BigDecimal BURNED = new BigDecimal("2585.625");

	@Test
	void restingUsesTheMifflinStJeorFormula() {
		// 10 x 80 + 6.25 x 175 - 5 x 35 + 5, and - 161 for a woman
		assertThat(CalorieCalculator.resting(profile(Sex.MALE, LocalDate.of(1991, 6, 15)), KILOS, TODAY))
				.isEqualByComparingTo("1723.75");
		assertThat(CalorieCalculator.resting(profile(Sex.FEMALE, LocalDate.of(1991, 6, 15)), KILOS, TODAY))
				.isEqualByComparingTo("1557.75");
		// The birthday is tomorrow: still 34
		assertThat(CalorieCalculator.resting(profile(Sex.MALE, LocalDate.of(1991, 6, 16)), KILOS, TODAY))
				.isEqualByComparingTo("1728.75");
	}

	@Test
	void burnedAddsTheDailyMovement() {
		Profile profile = profile(Sex.MALE, LocalDate.of(1991, 6, 15));
		String[] expected = { "2413.25", "2585.625", "2758", "3447.5" };
		for (ActivityLevel level : ActivityLevel.values()) {
			profile.setActivityLevel(level);
			assertThat(CalorieCalculator.burned(profile, KILOS, TODAY)).isEqualByComparingTo(expected[level.ordinal()]);
		}
	}

	@Test
	void theSuggestionFollowsTheGoalRoundedTo10() {
		assertThat(suggest(BURNED, GoalType.LOSE, 500, Sex.MALE)).isEqualTo(new Suggestion(2040, false, -500));
		assertThat(suggest(BURNED, GoalType.LOSE, 250, Sex.MALE)).isEqualTo(new Suggestion(2310, false, -250));
		assertThat(suggest(BURNED, GoalType.MAINTAIN, null, Sex.MALE)).isEqualTo(new Suggestion(2590, false, 0));
		assertThat(suggest(BURNED, GoalType.GAIN, 250, Sex.MALE)).isEqualTo(new Suggestion(2860, false, 250));
	}

	@Test
	void theSuggestionNeverGoesBelowTheHealthLimit() {
		// 1775 - 275 = 1500, exactly the limit
		assertThat(suggest(new BigDecimal("1775"), GoalType.LOSE, 250, Sex.MALE))
				.isEqualTo(new Suggestion(1500, false, -250));
		// 1764 - 275 = 1489 -> 1490, so 1500: (1500 - 1764) / 1.1 = -240
		assertThat(suggest(new BigDecimal("1764"), GoalType.LOSE, 250, Sex.MALE))
				.isEqualTo(new Suggestion(1500, true, -240));
		// 1700 - 550 = 1150, so 1200: (1200 - 1700) / 1.1 = -454.5
		assertThat(suggest(new BigDecimal("1700"), GoalType.LOSE, 500, Sex.FEMALE))
				.isEqualTo(new Suggestion(1200, true, -450));
	}

	@Test
	void theLowestTargetIsTheOneOfTheFastestLoss() {
		// 2585.625 - 990 = 1595.6
		assertThat(CalorieCalculator.lowestTarget(BURNED, Sex.MALE)).isEqualTo(1600);
		// 2400 - 990 = 1410, below the limit of a man
		assertThat(CalorieCalculator.lowestTarget(new BigDecimal("2400"), Sex.MALE)).isEqualTo(1500);
		assertThat(CalorieCalculator.lowestTarget(new BigDecimal("2400"), Sex.FEMALE)).isEqualTo(1410);
		assertThat(CalorieCalculator.lowestTarget(new BigDecimal("2000"), Sex.FEMALE)).isEqualTo(1200);
	}

	@Test
	void whenTheLimitIsMoreThanTheUserBurnsNoLossIsExpected() {
		// (1200 - 1156.4) / 1.1 = 39.6
		assertThat(suggest(new BigDecimal("1156.4"), GoalType.LOSE, 250, Sex.FEMALE))
				.isEqualTo(new Suggestion(1200, true, 40));
	}

	@Test
	void theSuggestionNeverGoesAboveTheHighestTarget() {
		// (6000 - 6075) / 1.1 = -68.2
		assertThat(suggest(new BigDecimal("6075"), GoalType.MAINTAIN, null, Sex.MALE))
				.isEqualTo(new Suggestion(6000, true, -70));
	}

	private static Suggestion suggest(BigDecimal burned, GoalType type, Integer gramsPerWeek, Sex sex) {
		return CalorieCalculator.suggest(burned, type, gramsPerWeek, sex);
	}

	private static Profile profile(Sex sex, LocalDate birthDate) {
		Profile profile = new Profile();
		profile.setHeightCm(new BigDecimal("175"));
		profile.setBirthDate(birthDate);
		profile.setSex(sex);
		profile.setActivityLevel(ActivityLevel.LIGHT_MOVEMENT);
		return profile;
	}
}
