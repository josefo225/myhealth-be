package com.shk.myhealth.dto.request;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.RecordStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PUT /api/v1/days/{date}/items/{id}}. The amounts are only for {@code CONFIRMED}: without any of them, it
 * is the planned one.
 *
 * @param status {@code PENDING} takes the answer back
 * @param amount in the food's unit
 */
public record DayAnswerRequest(
		@NotNull RecordStatus status,
		@DecimalMin(Limits.MIN_PORTION_AMOUNT) @DecimalMax(Limits.MAX_PORTION_AMOUNT)
		@Digits(integer = 4, fraction = 2) BigDecimal amount,
		@Valid IngredientPortion portion,
		@DecimalMin(Limits.MIN_PLAN_SERVINGS) @DecimalMax(Limits.MAX_PLAN_SERVINGS)
		@Digits(integer = 3, fraction = 2) BigDecimal servings,
		@NotNull Long version) {
}
