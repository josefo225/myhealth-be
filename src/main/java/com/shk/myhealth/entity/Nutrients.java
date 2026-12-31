package com.shk.myhealth.entity;

import java.math.BigDecimal;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** The calories and nutrients of an amount of food. The API sends and returns the same values. */
@Embeddable
public record Nutrients(
		@NotNull @DecimalMin("0") @Digits(integer = 5, fraction = 2) BigDecimal kcal,
		@NotNull @DecimalMin("0") @Digits(integer = 4, fraction = 2) BigDecimal proteinGrams,
		@NotNull @DecimalMin("0") @Digits(integer = 4, fraction = 2) BigDecimal carbsGrams,
		@NotNull @DecimalMin("0") @Digits(integer = 4, fraction = 2) BigDecimal fatGrams) {
}
