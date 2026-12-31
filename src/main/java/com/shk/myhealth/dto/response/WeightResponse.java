package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param bmi         with the height of the profile; {@code null} without a profile
 * @param composition {@code null} when the weight doesn't come from a machine
 */
public record WeightResponse(
		Long id,
		LocalDate date,
		BigDecimal kilos,
		BigDecimal bmi,
		BodyCompositionResponse composition,
		long version) {
}
