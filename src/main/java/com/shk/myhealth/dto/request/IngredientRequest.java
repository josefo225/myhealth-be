package com.shk.myhealth.dto.request;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.IngredientPortion;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * An ingredient of a recipe, with either {@code amount} or {@code portion}.
 *
 * @param amount in the food's unit
 */
public record IngredientRequest(
		@NotNull Long foodId,
		@DecimalMin(Limits.MIN_PORTION_AMOUNT) @DecimalMax(Limits.MAX_PORTION_AMOUNT)
		@Digits(integer = 4, fraction = 2) BigDecimal amount,
		@Valid IngredientPortion portion) {
}
