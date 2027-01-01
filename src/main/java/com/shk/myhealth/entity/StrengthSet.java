package com.shk.myhealth.entity;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * A set of an exercise of a strength session. The API sends and returns the same values. Which ones it has depends on
 * the exercise's {@link StrengthType}; the others are {@code null}.
 *
 * @param kilos  the printed ones, also of a dumbbell: never multiplied
 * @param warmUp it doesn't count in the volume or the best set
 * @param done   only the done ones count
 */
@Embeddable
public record StrengthSet(
		@PositiveOrZero @DecimalMax(Limits.MAX_SET_KILOS) @Digits(integer = 3, fraction = 2) BigDecimal kilos,
		@Min(1) @Max(Limits.MAX_REPETITIONS) Integer repetitions,
		@Min(1) @Max(Limits.MAX_SET_SECONDS) Integer seconds,
		boolean warmUp,
		boolean done) {

	/** With the kilos as the database returns them, so equal sets are equal. Only for valid values. */
	public StrengthSet normalized() {
		return kilos == null ? this : new StrengthSet(kilos.setScale(2), repetitions, seconds, warmUp, done);
	}

	public StrengthSet notDone() {
		return new StrengthSet(kilos, repetitions, seconds, warmUp, false);
	}
}
