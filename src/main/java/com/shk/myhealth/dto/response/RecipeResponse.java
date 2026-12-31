package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;

/**
 * @param total      the values of the whole recipe
 * @param perServing the values of one serving
 */
public record RecipeResponse(
		Long id,
		String name,
		int servings,
		List<Ingredient> ingredients,
		Nutrients total,
		Nutrients perServing,
		boolean active,
		long version) {

	/**
	 * @param amount  in the food's unit
	 * @param portion {@code null} when the user typed the amount
	 */
	public record Ingredient(IngredientFood food, BigDecimal amount, IngredientPortion portion, Nutrients nutrients) {
	}

	/** @param active {@code false} = hidden */
	public record IngredientFood(Long id, String name, FoodUnit unit, boolean active) {
	}
}
