package com.shk.myhealth.entity;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

/** The skinfolds of a session, in millimeters. {@code null} = not measured. The API sends and returns the same values. */
@Embeddable
public record Folds(
		@DecimalMin(Limits.MIN_FOLD_MM) @DecimalMax(Limits.MAX_FOLD_MM) @Digits(integer = 3, fraction = 1)
		BigDecimal chestMm,
		@DecimalMin(Limits.MIN_FOLD_MM) @DecimalMax(Limits.MAX_FOLD_MM) @Digits(integer = 3, fraction = 1)
		BigDecimal axillaMm,
		@DecimalMin(Limits.MIN_FOLD_MM) @DecimalMax(Limits.MAX_FOLD_MM) @Digits(integer = 3, fraction = 1)
		BigDecimal tricepsMm,
		@DecimalMin(Limits.MIN_FOLD_MM) @DecimalMax(Limits.MAX_FOLD_MM) @Digits(integer = 3, fraction = 1)
		BigDecimal subscapularMm,
		@DecimalMin(Limits.MIN_FOLD_MM) @DecimalMax(Limits.MAX_FOLD_MM) @Digits(integer = 3, fraction = 1)
		BigDecimal abdomenMm,
		@DecimalMin(Limits.MIN_FOLD_MM) @DecimalMax(Limits.MAX_FOLD_MM) @Digits(integer = 3, fraction = 1)
		BigDecimal suprailiacMm,
		@DecimalMin(Limits.MIN_FOLD_MM) @DecimalMax(Limits.MAX_FOLD_MM) @Digits(integer = 3, fraction = 1)
		BigDecimal thighMm) {
}
