package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Recipe;

class NutrientCalculatorTest {

	@Test
	void theValuesOfAnAmount() {
		Nutrients values = NutrientCalculator.of(food("30", "120", "3", "20.5", "2.5"), new BigDecimal("45"));

		assertThat(NutrientCalculator.rounded(values)).isEqualTo(nutrients("180.0", "4.5", "30.8", "3.8"));
	}

	@Test
	void nothingIsRoundedBeforeTheEnd() {
		// 1 g of each has 0.04 kcal: rounded one by one, three would be 0.0.
		Nutrients one = NutrientCalculator.of(food("100", "4", "0", "0", "0"), BigDecimal.ONE);
		Nutrients three = NutrientCalculator.add(NutrientCalculator.add(one, one), one);

		assertThat(NutrientCalculator.rounded(one).kcal()).isEqualByComparingTo("0");
		assertThat(NutrientCalculator.rounded(three).kcal()).isEqualByComparingTo("0.1");
	}

	@Test
	void divideGivesOnePart() {
		assertThat(NutrientCalculator.rounded(NutrientCalculator.divide(nutrients("100", "10", "1", "0"), 3)))
				.isEqualTo(nutrients("33.3", "3.3", "0.3", "0.0"));
	}

	@Test
	void theServingsOfARecipe() {
		Recipe recipe = new Recipe();
		recipe.setServings(3);
		recipe.setIngredients(List.of(new FoodAmount(food("100", "100", "10", "1", "0"), new BigDecimal("50"), null),
				new FoodAmount(food("100", "200", "0", "0", "0"), new BigDecimal("50"), null)));

		assertThat(NutrientCalculator.total(recipe).kcal()).isEqualByComparingTo("150");
		// Half of one third of 150
		assertThat(NutrientCalculator.of(new PlanItem(null, null, recipe, new BigDecimal("0.5"))).kcal())
				.isEqualByComparingTo("25");
	}

	private static Food food(String amount, String kcal, String protein, String carbs, String fat) {
		Food food = new Food();
		food.setAmount(new BigDecimal(amount));
		food.setNutrients(nutrients(kcal, protein, carbs, fat));
		return food;
	}

	private static Nutrients nutrients(String kcal, String protein, String carbs, String fat) {
		return new Nutrients(new BigDecimal(kcal), new BigDecimal(protein), new BigDecimal(carbs), new BigDecimal(fat));
	}
}
