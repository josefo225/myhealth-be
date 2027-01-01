package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.function.UnaryOperator;

import com.shk.myhealth.entity.DayItem;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.ItemValues;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Recipe;
import com.shk.myhealth.entity.RecordStatus;

/** The values of an amount of food. Nothing is rounded until {@link #rounded}, for the response. */
final class NutrientCalculator {

	static final Nutrients ZERO = new Nutrients(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

	private NutrientCalculator() {
	}

	/** @param amount in the food's unit */
	static Nutrients of(Food food, BigDecimal amount) {
		return scale(food.getNutrients(), food.getAmount(), amount);
	}

	static Nutrients of(FoodAmount foodAmount) {
		return of(foodAmount.food(), foodAmount.amount());
	}

	/** The whole recipe. */
	static Nutrients total(Recipe recipe) {
		return recipe.getIngredients().stream().map(NutrientCalculator::of).reduce(ZERO, NutrientCalculator::add);
	}

	static Nutrients of(PlanItem item) {
		return item.recipe() == null ? of(item.foodAmount()) : of(values(item.recipe()), item.servings());
	}

	/** @param amount in the same unit as the one of the values */
	static Nutrients of(ItemValues values, BigDecimal amount) {
		return scale(values.nutrients(), values.amount(), amount);
	}

	/** With the current values while it isn't confirmed. */
	static Nutrients of(DayItem item) {
		return of(values(item), (item.getActual() == null ? item.getPlanned() : item.getActual()).quantity());
	}

	/** What was eaten in those items: only what is confirmed counts. */
	static Nutrients eaten(Collection<DayItem> items) {
		return items.stream().filter(item -> item.getStatus() == RecordStatus.CONFIRMED).map(NutrientCalculator::of)
				.reduce(ZERO, NutrientCalculator::add);
	}

	/** The saved values of a confirmed item, or the current ones of its food or recipe. */
	static ItemValues values(DayItem item) {
		if (item.getValues() != null) {
			return item.getValues();
		}
		return item.getRecipe() == null ? values(item.getFood()) : values(item.getRecipe());
	}

	private static ItemValues values(Food food) {
		return new ItemValues(food.getName(), food.getAmount(), food.getNutrients());
	}

	private static ItemValues values(Recipe recipe) {
		return new ItemValues(recipe.getName(), BigDecimal.valueOf(recipe.getServings()), total(recipe));
	}

	/** From the values of an amount to the ones of another. */
	private static Nutrients scale(Nutrients nutrients, BigDecimal from, BigDecimal to) {
		return each(nutrients, value -> value.multiply(to).divide(from, MathContext.DECIMAL128));
	}

	static Nutrients add(Nutrients a, Nutrients b) {
		return new Nutrients(a.kcal().add(b.kcal()), a.proteinGrams().add(b.proteinGrams()),
				a.carbsGrams().add(b.carbsGrams()), a.fatGrams().add(b.fatGrams()));
	}

	static Nutrients divide(Nutrients nutrients, int parts) {
		return each(nutrients, value -> value.divide(BigDecimal.valueOf(parts), MathContext.DECIMAL128));
	}

	/** As the database keeps them, with 4 decimals. */
	static Nutrients toSave(Nutrients nutrients) {
		return each(nutrients, value -> value.setScale(4, RoundingMode.HALF_UP));
	}

	/** With 1 decimal. */
	static Nutrients rounded(Nutrients nutrients) {
		return each(nutrients, value -> value.setScale(1, RoundingMode.HALF_UP));
	}

	private static Nutrients each(Nutrients nutrients, UnaryOperator<BigDecimal> change) {
		return new Nutrients(change.apply(nutrients.kcal()), change.apply(nutrients.proteinGrams()),
				change.apply(nutrients.carbsGrams()), change.apply(nutrients.fatGrams()));
	}
}
