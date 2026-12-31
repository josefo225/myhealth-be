package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.shk.myhealth.dto.response.BodyPercents;
import com.shk.myhealth.entity.BodyComposition;
import com.shk.myhealth.entity.Machine;

/** The expected numbers are calculated by hand. */
class BodyCalculatorTest {

	private static final BigDecimal KILOS = new BigDecimal("80");

	@Test
	void bmiIsKilosByHeightSquared() {
		// 80 / 1.755² = 25.97
		assertThat(BodyCalculator.bmi(KILOS, new BigDecimal("175.5"))).isEqualTo("26.0");
	}

	@Test
	void percentToKilos() {
		assertThat(BodyCalculator.kilos(new BigDecimal("20.55"), KILOS)).isEqualTo("16.44");
	}

	@Test
	void eachPartHasItsPercentAndAMissingOneHasNone() {
		assertThat(BodyCalculator.percents(body("16.5", "46", null, "3.5"), KILOS)).isEqualTo(new BodyPercents(
				new BigDecimal("20.6"), null, new BigDecimal("57.5"), null, new BigDecimal("4.4"), null));
	}

	@Test
	void thePartsAddUpWithinHalfAKilo() {
		// 16 + 46 + 14 + 4 = 80
		assertThat(BodyCalculator.addsUp(body("16", "46", "14", "4"), KILOS)).isTrue();
		assertThat(BodyCalculator.addsUp(body("16.5", "46", "14", "4"), KILOS)).isTrue();
		assertThat(BodyCalculator.addsUp(body("15.5", "46", "14", "4"), KILOS)).isTrue();
		assertThat(BodyCalculator.addsUp(body("16.51", "46", "14", "4"), KILOS)).isFalse();
		assertThat(BodyCalculator.addsUp(body("15.49", "46", "14", "4"), KILOS)).isFalse();
	}

	@Test
	void withoutTheFourPartsItNeverAddsUp() {
		assertThat(BodyCalculator.addsUp(body("16", null, "14", "4"), KILOS)).isFalse();
		assertThat(BodyCalculator.addsUp(body("16", "46", null, "4"), KILOS)).isFalse();
		assertThat(BodyCalculator.addsUp(body("34", "46", "14", null), KILOS)).isFalse();
	}

	private static BodyComposition body(String fat, String water, String protein, String mineral) {
		return new BodyComposition(Machine.INBODY, number(fat), null, null, number(water), number(protein), number(mineral),
				null, null, null, null, null, null, null, null, null, null, null, null, null, null);
	}

	private static BigDecimal number(String value) {
		return value == null ? null : new BigDecimal(value);
	}

	@Test
	void theWaistHipRatioNeedsBothMeasures() {
		BigDecimal waist = new BigDecimal("85.5");
		BigDecimal hips = new BigDecimal("98");

		// 85.5 / 98 = 0.872
		assertThat(BodyCalculator.waistHipRatio(waist, hips)).isEqualByComparingTo("0.87");
		assertThat(BodyCalculator.waistHipRatio(null, hips)).isNull();
		assertThat(BodyCalculator.waistHipRatio(waist, null)).isNull();
	}
}
