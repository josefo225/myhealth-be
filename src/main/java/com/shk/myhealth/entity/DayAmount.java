package com.shk.myhealth.entity;

import java.math.BigDecimal;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;

/**
 * How much of a food or a recipe an item of a day has.
 *
 * @param amount   in the food's unit; {@code null} in a recipe
 * @param portion  {@code null} in a recipe, or when the user typed the amount
 * @param servings {@code null} in a food
 */
@Embeddable
public record DayAmount(BigDecimal amount, @Embedded IngredientPortion portion, BigDecimal servings) {

	/** In the food's unit, or in servings of the recipe. */
	public BigDecimal quantity() {
		return servings == null ? amount : servings;
	}
}
