package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.shk.myhealth.entity.Measures;

/** @param waistHipRatio {@code null} without the waist or the hips */
public record TapeMeasureResponse(
		Long id,
		LocalDate date,
		Measures measures,
		BigDecimal waistHipRatio,
		long version) {
}
