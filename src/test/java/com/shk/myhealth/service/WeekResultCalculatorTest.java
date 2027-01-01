package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.shk.myhealth.dto.response.BalanceWeekResponse.Real;
import com.shk.myhealth.dto.response.BalanceWeekResponse.Status;
import com.shk.myhealth.entity.GoalType;
import com.shk.myhealth.service.WeekResultCalculator.Week;

class WeekResultCalculatorTest {

	private static final LocalDate MONDAY = LocalDate.of(2026, 1, 5);

	/** On track includes its two limits. */
	@ParameterizedTest
	@CsvSource(nullValues = "-", value = {
			// 500 ± 150, because half of it is more.
			"LOSE, 500, -350, ON_TRACK", "LOSE, 500, -349, SLOWER", "LOSE, 500, -650, ON_TRACK",
			"LOSE, 500, -651, FASTER",
			// 250 ± 125.
			"LOSE, 250, -125, ON_TRACK", "LOSE, 250, -124, SLOWER", "LOSE, 250, -375, ON_TRACK",
			"LOSE, 250, -376, FASTER",
			// Half of 300 is 150, and with 299 it is 149.5.
			"LOSE, 300, -150, ON_TRACK", "LOSE, 300, -450, ON_TRACK", "LOSE, 299, -150, ON_TRACK",
			"LOSE, 299, -149, SLOWER", "LOSE, 299, -448, ON_TRACK", "LOSE, 299, -449, FASTER",
			"GAIN, 250, 125, ON_TRACK", "GAIN, 250, 124, SLOWER", "GAIN, 250, 375, ON_TRACK", "GAIN, 250, 376, FASTER",
			// No change, and the opposite direction.
			"LOSE, 50, 0, SLOWER", "LOSE, 250, 400, SLOWER", "GAIN, 250, -400, SLOWER",
			"MAINTAIN, -, 0, ON_TRACK", "MAINTAIN, -, -150, ON_TRACK", "MAINTAIN, -, 150, ON_TRACK",
			"MAINTAIN, -, -151, LOSING", "MAINTAIN, -, 151, GAINING" })
	void theLimitsOfEachResult(GoalType type, Integer speed, int actual, Status status) {
		assertThat(WeekResultCalculator.status(type, speed, actual)).isEqualTo(status);
	}

	@Test
	void eachWeekHasTheSameImportance() {
		// (2000 + 2200) / 2 = 2100, although one has 7 days and the other 5. 2100 + 1.1 × 300 = 2430.
		assertThat(WeekResultCalculator.real(List.of(week(0, 7, "2000", "80"), week(1, 5, "2200", "79.7"))))
				.isEqualTo(new Real(-300, 2100, 2430, List.of(MONDAY, MONDAY.plusWeeks(1))));
	}

	@Test
	void theSpeedIsRoundedOnlyAtTheEnd() {
		// 80 - 79.9985 = 0.0015 kg: 1.5 g, and -0.5 in each of 3 weeks. Halves go away from zero.
		assertThat(WeekResultCalculator.real(List.of(week(0, 7, "2000", "80"), week(3, 7, "2000", "79.9985")))
				.gramsPerWeek()).isEqualTo(-1);
		assertThat(WeekResultCalculator.real(List.of(week(0, 7, "2000", "80"), week(3, 7, "2000", "79.9986")))
				.gramsPerWeek()).isZero();
	}

	@Test
	void fourDaysAreNotEnough() {
		assertThat(WeekResultCalculator.real(List.of(week(0, 4, "2000", "80"), week(1, 7, "2000", "80")))).isNull();
		assertThat(WeekResultCalculator.real(List.of(week(0, 5, "2000", "80"), week(1, 5, "2000", "80")))).isNotNull();
	}

	private static Week week(int number, int counted, String eaten, String kilos) {
		return new Week(MONDAY.plusWeeks(number), counted, new BigDecimal(eaten), new BigDecimal(kilos));
	}
}
