package com.shk.myhealth.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * An amount of a food, in a recipe or in the weekly plan.
 *
 * @param amount  in the food's unit. With a portion, what it was when the recipe or the day was saved
 * @param portion {@code null} when the user typed the amount
 */
@Embeddable
public record FoodAmount(
		@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "food_id") Food food,
		BigDecimal amount,
		@Embedded IngredientPortion portion) {

	/** For the response. */
	public BigDecimal roundedAmount() {
		return amount.setScale(2, RoundingMode.HALF_UP);
	}
}
