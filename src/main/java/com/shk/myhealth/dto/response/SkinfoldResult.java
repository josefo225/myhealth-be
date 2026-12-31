package com.shk.myhealth.dto.response;

import java.math.BigDecimal;

import com.shk.myhealth.entity.SkinfoldMethod;

/**
 * The body fat that a method estimates. Lean is everything that isn't fat.
 *
 * @param fatPercent      {@code null}, like the others, when {@code outsideFormula}
 * @param fatKilos        {@code null} also without a weight up to that day
 * @param outsideStudyAge the study had nobody of that age, so the result is less reliable
 * @param outsideFormula  the folds are too thick or too thin for the formula
 */
public record SkinfoldResult(
		SkinfoldMethod method,
		BigDecimal fatPercent,
		BigDecimal leanPercent,
		BigDecimal fatKilos,
		BigDecimal leanKilos,
		boolean outsideStudyAge,
		boolean outsideFormula) {
}
