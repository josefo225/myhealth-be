package com.shk.myhealth.service;

import java.util.HashMap;
import java.util.Map;

import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Portion;
import com.shk.myhealth.exception.BusinessRuleException;

/** The rules of a food in a recipe, in the weekly plan or in a day. */
final class FoodAmounts {

	private FoodAmounts() {
	}

	/**
	 * @param resource start of the error codes, e.g. {@code "recipe"}
	 * @param food     the user's food with the request's id; {@code null} when they don't have it
	 * @param present  the recipe or the day already has the food, so it can stay when it is hidden
	 * @param position where it is in the request, for the errors
	 */
	static FoodAmount create(String resource, IngredientRequest request, Food food, boolean present,
			Map<String, Object> position) {
		if ((request.amount() == null) == (request.portion() == null)) {
			throw new BusinessRuleException(resource + ".amountOrPortion",
					"Each food needs an amount or a portion, and not both", position);
		}
		if (food == null) {
			throw new BusinessRuleException("food.unknown", "The food doesn't exist", Map.of("foodId", request.foodId()));
		}
		checkHidden(resource, food, present);
		return request.portion() == null ? new FoodAmount(food, request.amount(), null)
				: withPortion(resource, food, request.portion());
	}

	/** @param present see {@link #create} */
	static void checkHidden(String resource, Food food, boolean present) {
		if (!food.isActive() && !present) {
			throw new BusinessRuleException(resource + ".foodHidden", "A hidden food can't be added", args(food));
		}
	}

	/** The amount comes from the food's portion as it is now. */
	private static FoodAmount withPortion(String resource, Food food, IngredientPortion chosen) {
		Portion portion = food.getPortions().stream().filter(option -> option.name().equalsIgnoreCase(chosen.name()))
				.findFirst().orElseThrow(() -> {
					Map<String, Object> args = args(food);
					args.put("portion", chosen.name());
					return new BusinessRuleException(resource + ".portionUnknown", "The food doesn't have that portion", args);
				});
		return new FoodAmount(food, portion.amount().multiply(chosen.quantity()),
				new IngredientPortion(portion.name(), chosen.quantity()));
	}

	private static Map<String, Object> args(Food food) {
		return new HashMap<>(Map.of("foodId", food.getId(), "foodName", food.getName()));
	}
}
