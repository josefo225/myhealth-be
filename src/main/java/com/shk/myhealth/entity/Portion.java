package com.shk.myhealth.entity;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A named portion of a food, e.g. "1 slice" = 30. The API sends and returns the same values.
 *
 * @param amount in the food's unit
 */
@Embeddable
public record Portion(
		@NotBlank @Size(max = Limits.MAX_PORTION_NAME) String name,
		@NotNull @DecimalMin(Limits.MIN_PORTION_AMOUNT) @DecimalMax(Limits.MAX_PORTION_AMOUNT)
		@Digits(integer = 4, fraction = 2) BigDecimal amount) {

	public Portion {
		name = name == null ? null : name.strip();
	}
}
