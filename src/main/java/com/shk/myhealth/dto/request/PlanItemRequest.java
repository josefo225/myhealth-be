package com.shk.myhealth.dto.request;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.IngredientPortion;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

/**
 * Something to eat in a meal of the plan: a food with either {@code amount} or {@code portion}, or a recipe with
 * {@code servings}.
 *
 * @param amount in the food's unit
 */
public record PlanItemRequest(
		Long foodId,
		@DecimalMin(Limits.MIN_PORTION_AMOUNT) @DecimalMax(Limits.MAX_PORTION_AMOUNT)
		@Digits(integer = 4, fraction = 2) BigDecimal amount,
		@Valid IngredientPortion portion,
		Long recipeId,
		@DecimalMin(Limits.MIN_PLAN_SERVINGS) @DecimalMax(Limits.MAX_PLAN_SERVINGS)
		@Digits(integer = 3, fraction = 2) BigDecimal servings) {
}
