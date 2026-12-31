package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.RecordStatus;

/**
 * @param activityLevel the one of the profile when the day was opened
 * @param recorded      something is confirmed, skipped or added
 * @param meals         all the user's meals, in order, also the empty ones
 * @param total         only of what is confirmed
 */
public record DayResponse(LocalDate date, ActivityLevel activityLevel, boolean recorded, List<DayMeal> meals,
		Nutrients total) {

	/** @param total only of what is confirmed */
	public record DayMeal(Long id, String name, List<Item> items, Nutrients total) {
	}

	/**
	 * A food or a recipe: the other one is {@code null}. A confirmed item has the name and the values it had then; the
	 * others, the current ones.
	 *
	 * @param planned   {@code null} when the user added it
	 * @param actual    {@code null} when it isn't confirmed
	 * @param nutrients of {@code actual}, or of {@code planned} when it isn't confirmed
	 */
	public record Item(Long id, RecordStatus status, RecipeResponse.IngredientFood food, PlanDayResponse.ItemRecipe recipe,
			Amount planned, Amount actual, Nutrients nutrients, long version) {
	}

	/**
	 * @param amount   in the food's unit; {@code null} in a recipe
	 * @param portion  {@code null} in a recipe, or when the user typed the amount
	 * @param servings {@code null} in a food
	 */
	public record Amount(BigDecimal amount, IngredientPortion portion, BigDecimal servings) {
	}
}
