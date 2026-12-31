package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.function.UnaryOperator;

import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Recipe;

/** The values of an amount of food. Nothing is rounded until {@link #rounded}, for the response. */
final class NutrientCalculator {

	static final Nutrients ZERO = new Nutrients(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

	private NutrientCalculator() {
	}

	/** @param amount in the food's unit */
	static Nutrients of(Food food, BigDecimal amount) {
		return each(food.getNutrients(),
				value -> value.multiply(amount).divide(food.getAmount(), MathContext.DECIMAL128));
	}

	static Nutrients of(FoodAmount foodAmount) {
		return of(foodAmount.food(), foodAmount.amount());
	}

	/** The whole recipe. */
	static Nutrients total(Recipe recipe) {
		return recipe.getIngredients().stream().map(NutrientCalculator::of).reduce(ZERO, NutrientCalculator::add);
	}

	static Nutrients of(PlanItem item) {
		return item.recipe() == null ? of(item.foodAmount()) : each(total(item.recipe()), value -> value
				.multiply(item.servings()).divide(BigDecimal.valueOf(item.recipe().getServings()), MathContext.DECIMAL128));
	}

	static Nutrients add(Nutrients a, Nutrients b) {
		return new Nutrients(a.kcal().add(b.kcal()), a.proteinGrams().add(b.proteinGrams()),
				a.carbsGrams().add(b.carbsGrams()), a.fatGrams().add(b.fatGrams()));
	}

	static Nutrients divide(Nutrients nutrients, int parts) {
		return each(nutrients, value -> value.divide(BigDecimal.valueOf(parts), MathContext.DECIMAL128));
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
