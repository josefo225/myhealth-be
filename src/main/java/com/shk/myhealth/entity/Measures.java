package com.shk.myhealth.entity;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

/** Body measures taken with a tape, in centimeters. {@code null} = not measured. The arms are relaxed. */
@Embeddable
public record Measures(
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal neckCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal shouldersCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal chestCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal waistCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal hipsCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal leftArmCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal rightArmCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal leftForearmCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal rightForearmCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal leftThighCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal rightThighCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal leftCalfCm,
		@DecimalMin(Limits.MIN_TAPE_CM) @DecimalMax(Limits.MAX_TAPE_CM) @Digits(integer = 3, fraction = 1)
		BigDecimal rightCalfCm) {
}
