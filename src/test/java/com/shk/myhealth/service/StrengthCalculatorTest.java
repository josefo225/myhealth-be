package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.shk.myhealth.entity.StrengthSet;
import com.shk.myhealth.entity.StrengthType;

class StrengthCalculatorTest {

	private static final StrengthSet WARM_UP = weight("100", 10, true, true);
	private static final StrengthSet NOT_DONE = weight("90", 10, false, false);

	@Test
	void onlyTheDoneSetsWithoutTheWarmUpCount() {
		List<StrengthSet> sets = List.of(WARM_UP, weight("60", 8, false, true), weight("62.5", 6, false, true), NOT_DONE);

		// 60 x 8 + 62.5 x 6
		assertThat(StrengthCalculator.volume(StrengthType.WEIGHT, sets)).isEqualByComparingTo("855");
		assertThat(StrengthCalculator.best(sets)).isEqualTo(weight("62.5", 6, false, true));
	}

	@Test
	void withTheSameKilosTheBestHasMoreRepetitions() {
		assertThat(StrengthCalculator.best(List.of(weight("60", 7, false, true), weight("60", 8, false, true),
				weight("50", 20, false, true)))).isEqualTo(weight("60", 8, false, true));
	}

	@Test
	void withoutKilosThereIsNoVolumeAndTheBestHasMoreRepetitionsOrSeconds() {
		List<StrengthSet> repetitions = List.of(new StrengthSet(null, 9, null, false, true),
				new StrengthSet(null, 12, null, false, true));
		List<StrengthSet> seconds = List.of(new StrengthSet(null, null, 60, false, true),
				new StrengthSet(null, null, 45, false, true));

		assertThat(StrengthCalculator.volume(StrengthType.BODY_WEIGHT, repetitions)).isNull();
		assertThat(StrengthCalculator.best(repetitions).repetitions()).isEqualTo(12);
		assertThat(StrengthCalculator.volume(StrengthType.TIME, seconds)).isNull();
		assertThat(StrengthCalculator.best(seconds).seconds()).isEqualTo(60);
	}

	@Test
	void withoutDoneSetsTheVolumeIsZeroAndThereIsNoBest() {
		assertThat(StrengthCalculator.volume(StrengthType.WEIGHT, List.of(WARM_UP, NOT_DONE))).isZero();
		assertThat(StrengthCalculator.best(List.of(WARM_UP, NOT_DONE))).isNull();
	}

	private static StrengthSet weight(String kilos, int repetitions, boolean warmUp, boolean done) {
		return new StrengthSet(new BigDecimal(kilos), repetitions, null, warmUp, done);
	}
}
