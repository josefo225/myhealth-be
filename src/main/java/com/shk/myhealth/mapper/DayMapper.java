package com.shk.myhealth.mapper;

import java.math.RoundingMode;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.dto.response.RecipeResponse;
import com.shk.myhealth.entity.DayAmount;
import com.shk.myhealth.entity.DayItem;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Recipe;

@Mapper
public interface DayMapper {

	/** @param name the one of the food or the recipe, which can be an old one */
	@Mapping(target = "food", expression = "java(food(item.getFood(), name))")
	@Mapping(target = "recipe", expression = "java(recipe(item.getRecipe(), name))")
	DayResponse.Item toResponse(DayItem item, String name, Nutrients nutrients);

	default RecipeResponse.IngredientFood food(Food food, String name) {
		return food == null ? null
				: new RecipeResponse.IngredientFood(food.getId(), name, food.getUnit(), food.isActive());
	}

	default PlanDayResponse.ItemRecipe recipe(Recipe recipe, String name) {
		return recipe == null ? null : new PlanDayResponse.ItemRecipe(recipe.getId(), name, recipe.isActive());
	}

	default DayResponse.Amount toResponse(DayAmount amount) {
		return amount == null ? null
				: new DayResponse.Amount(amount.amount() == null ? null : amount.amount().setScale(2, RoundingMode.HALF_UP),
						amount.portion(), amount.servings());
	}
}
