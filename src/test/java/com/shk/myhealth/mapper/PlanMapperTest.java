package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.dto.response.RecipeResponse;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Recipe;

class PlanMapperTest {

	private static final Nutrients VALUES = new Nutrients(BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE);

	private final PlanMapper mapper = Mappers.getMapper(PlanMapper.class);

	@Test
	void aFoodHasNoRecipe() {
		Food food = new Food();
		food.setId(5L);
		food.setName("Milk");
		food.setUnit(FoodUnit.ML);
		IngredientPortion portion = new IngredientPortion("1 cup", BigDecimal.TWO);
		PlanItem item = new PlanItem(null, new FoodAmount(food, new BigDecimal("480.0050"), portion), null, null);

		assertThat(mapper.toResponse(item, VALUES)).isEqualTo(
				new PlanDayResponse.Item(new RecipeResponse.IngredientFood(5L, "Milk", FoodUnit.ML, true),
						new BigDecimal("480.01"), portion, null, null, VALUES));
	}

	@Test
	void aRecipeHasNoFood() {
		Recipe recipe = new Recipe();
		recipe.setId(7L);
		recipe.setName("Toast");
		recipe.setActive(false);

		assertThat(mapper.toResponse(new PlanItem(null, null, recipe, new BigDecimal("0.5")), VALUES)).isEqualTo(
				new PlanDayResponse.Item(null, null, null, new PlanDayResponse.ItemRecipe(7L, "Toast", false),
						new BigDecimal("0.5"), VALUES));
	}
}
