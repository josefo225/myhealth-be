package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.List;

import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;

/**
 * @param meals   all the user's meals, in order, also the empty ones
 * @param version {@code null} when the day was never saved
 */
public record PlanDayResponse(DayOfWeek day, List<PlanMeal> meals, Nutrients total, Long version) {

	public record PlanMeal(Long id, String name, List<Item> items, Nutrients total) {
	}

	/**
	 * A food or a recipe: the fields of the other one are {@code null}.
	 *
	 * @param amount  in the food's unit
	 * @param portion also {@code null} when the user typed the amount
	 */
	public record Item(RecipeResponse.IngredientFood food, BigDecimal amount, IngredientPortion portion, ItemRecipe recipe,
			BigDecimal servings, Nutrients nutrients) {
	}

	/** @param active {@code false} = hidden */
	public record ItemRecipe(Long id, String name, boolean active) {
	}
}
