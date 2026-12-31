package com.shk.myhealth.entity;

import java.math.BigDecimal;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Something to eat in a meal of the weekly plan: a food or a recipe.
 *
 * @param foodAmount {@code null} when it is a recipe
 * @param recipe     {@code null} when it is a food
 * @param servings   of the recipe
 */
@Embeddable
public record PlanItem(
		@ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "meal_id") Meal meal,
		@Embedded FoodAmount foodAmount,
		@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "recipe_id") Recipe recipe,
		BigDecimal servings) {
}
