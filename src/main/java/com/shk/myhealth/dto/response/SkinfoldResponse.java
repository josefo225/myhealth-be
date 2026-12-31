package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.shk.myhealth.entity.Folds;

/**
 * @param results     one per method that has all its folds; empty when none has them
 * @param weightKilos the last weight up to that day; {@code null} without one
 */
public record SkinfoldResponse(
		Long id,
		LocalDate date,
		Folds folds,
		List<SkinfoldResult> results,
		BigDecimal weightKilos,
		LocalDate weightDate,
		long version) {
}
