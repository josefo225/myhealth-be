package com.shk.myhealth.entity;

import java.math.BigDecimal;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * An amount of a food in a recipe.
 *
 * @param amount  in the food's unit. With a portion, what it was when the recipe was saved
 * @param portion {@code null} when the user typed the amount
 */
@Embeddable
public record RecipeIngredient(
		@ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "food_id") Food food,
		BigDecimal amount,
		@Embedded IngredientPortion portion) {
}
