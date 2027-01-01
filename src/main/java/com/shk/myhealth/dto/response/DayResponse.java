package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.RecordStatus;

/**
 * @param activityLevel   the one of the profile when the day was opened
 * @param recorded        something is confirmed, skipped or added; the watch's calories don't count for it
 * @param meals           all the user's meals, in order, also the empty ones
 * @param total           only of the confirmed foods and recipes, never with the exercises
 * @param exerciseKcal    only of the confirmed exercises; {@code null} when the watch's calories replace them
 * @param outsideStudyAge the user's age that day is outside the Compendium's: the estimates are less reliable
 */
public record DayResponse(LocalDate date, ActivityLevel activityLevel, boolean recorded, List<DayMeal> meals,
		Nutrients total, List<DayExercise> exercises, Integer exerciseKcal, boolean outsideStudyAge, Watch watch) {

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

	/**
	 * @param plannedMinutes {@code null} when the user added it
	 * @param minutes        {@code null} when it isn't confirmed
	 * @param kcal           of {@code minutes}, or of {@code plannedMinutes} when it isn't confirmed; then {@code null} if
	 *                       the user has no weight up to that day
	 * @param kcalTyped      {@code true} = typed by the user; {@code false} = an estimate
	 */
	public record DayExercise(Long id, RecordStatus status, Exercise exercise, String level, Integer plannedMinutes,
			Integer minutes, Integer kcal, boolean kcalTyped, long version) {
	}

	/** @param activeKcal {@code null} when they weren't typed */
	public record Watch(Integer activeKcal, long version) {
	}
}
