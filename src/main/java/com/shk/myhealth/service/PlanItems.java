package com.shk.myhealth.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Component;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.dto.request.PlanDayRequest.PlanMealRequest;
import com.shk.myhealth.dto.request.PlanItemRequest;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.Meal;
import com.shk.myhealth.entity.PlanDay;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Recipe;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.repository.FoodRepository;
import com.shk.myhealth.repository.RecipeRepository;

/** The foods and recipes of the weekly plan and of the daily record, and the rules for what a day can have. */
@Component
class PlanItems {

	private final FoodRepository foodRepository;
	private final RecipeRepository recipeRepository;
	private final CurrentUser currentUser;

	PlanItems(FoodRepository foodRepository, RecipeRepository recipeRepository, CurrentUser currentUser) {
		this.foodRepository = foodRepository;
		this.recipeRepository = recipeRepository;
		this.currentUser = currentUser;
	}

	private record Available(Map<Long, Food> foods, Map<Long, Recipe> recipes) {
	}

	/**
	 * Loads those foods and recipes, always with two queries. Hibernate then finds them in the session, instead of asking
	 * for them in small groups.
	 */
	void load(Set<Long> foodIds, Set<Long> recipeIds) {
		find(foodIds, recipeIds);
	}

	/** The same with the ones of those days. */
	void load(Collection<PlanDay> days) {
		load(days.stream().flatMap(day -> foodIds(day).stream()).collect(Collectors.toSet()),
				days.stream().flatMap(day -> recipeIds(day).stream()).collect(Collectors.toSet()));
	}

	/** Whether the items of a day can be copied to another one: what is hidden, only when that day already has it. */
	static void checkCopy(PlanDay source, PlanDay target) {
		Set<Long> targetFoods = foodIds(target);
		Set<Long> targetRecipes = recipeIds(target);
		for (PlanItem item : source.getItems()) {
			if (item.recipe() == null) {
				Food food = item.foodAmount().food();
				FoodAmounts.checkHidden("plan", food, targetFoods.contains(food.getId()));
			} else {
				checkHidden("plan", item.recipe(), targetRecipes);
			}
		}
	}

	/** @param planDay before the change: what it has can stay, also hidden */
	List<PlanItem> items(List<PlanMealRequest> requests, List<Meal> meals, PlanDay planDay) {
		List<PlanItemRequest> all = requests.stream().flatMap(meal -> meal.items().stream()).toList();
		Available available = find(
				all.stream().map(PlanItemRequest::foodId).filter(Objects::nonNull).collect(Collectors.toSet()),
				all.stream().map(PlanItemRequest::recipeId).filter(Objects::nonNull).collect(Collectors.toSet()));
		Set<Long> currentFoods = foodIds(planDay);
		Set<Long> currentRecipes = recipeIds(planDay);
		Set<Long> usedMeals = new HashSet<>();
		List<PlanItem> items = new ArrayList<>();
		for (PlanMealRequest request : requests) {
			Meal meal = meal(meals, request.mealId());
			if (!usedMeals.add(meal.getId())) {
				throw new BusinessRuleException("plan.mealRepeated", "The same meal is twice in the day",
						Map.of("mealId", meal.getId()));
			}
			int position = 0;
			for (PlanItemRequest item : request.items()) {
				Map<String, Object> where = Map.of("mealId", meal.getId(), "position", position++);
				items.add(create("plan", meal, item, available, currentFoods, currentRecipes, where));
			}
		}
		return items;
	}

	/**
	 * One item that isn't in the plan, with the same rules.
	 *
	 * @param resource       start of the error codes
	 * @param currentFoods   the ones the day already has, which can also be hidden
	 * @param currentRecipes the same
	 */
	PlanItem item(String resource, Meal meal, PlanItemRequest request, Set<Long> currentFoods,
			Set<Long> currentRecipes) {
		Available available = find(Stream.ofNullable(request.foodId()).collect(Collectors.toSet()),
				Stream.ofNullable(request.recipeId()).collect(Collectors.toSet()));
		return create(resource, meal, request, available, currentFoods, currentRecipes, Map.of());
	}

	static Meal meal(List<Meal> meals, Long id) {
		return meals.stream().filter(option -> option.getId().equals(id)).findFirst().orElseThrow(
				() -> new BusinessRuleException("meal.unknown", "The meal doesn't exist", Map.of("mealId", id)));
	}

	/** @param where where it is in the request, for the errors */
	private static PlanItem create(String resource, Meal meal, PlanItemRequest item, Available available,
			Set<Long> currentFoods, Set<Long> currentRecipes, Map<String, Object> where) {
		checkFoodOrRecipe(resource, item, where);
		if (item.foodId() == null) {
			return new PlanItem(meal, null, recipe(resource, item.recipeId(), available, currentRecipes), item.servings());
		}
		return new PlanItem(meal, FoodAmounts.create(resource,
				new IngredientRequest(item.foodId(), item.amount(), item.portion()),
				available.foods().get(item.foodId()), currentFoods.contains(item.foodId()), where), null, null);
	}

	private static void checkFoodOrRecipe(String resource, PlanItemRequest item, Map<String, Object> where) {
		boolean food = item.foodId() != null && item.recipeId() == null && item.servings() == null;
		boolean recipe = item.recipeId() != null && item.servings() != null && item.foodId() == null
				&& item.amount() == null && item.portion() == null;
		if (!food && !recipe) {
			throw new BusinessRuleException(resource + ".foodOrRecipe",
					"Each item is a food with its amount or portion, or a recipe with its servings", where);
		}
	}

	private static Recipe recipe(String resource, Long id, Available available, Set<Long> currentRecipes) {
		Recipe recipe = available.recipes().get(id);
		if (recipe == null) {
			throw new BusinessRuleException("recipe.unknown", "The recipe doesn't exist", Map.of("recipeId", id));
		}
		checkHidden(resource, recipe, currentRecipes);
		return recipe;
	}

	private static void checkHidden(String resource, Recipe recipe, Set<Long> currentRecipes) {
		if (!recipe.isActive() && !currentRecipes.contains(recipe.getId())) {
			throw new BusinessRuleException(resource + ".recipeHidden", "A hidden recipe can't be added",
					Map.of("recipeId", recipe.getId(), "recipeName", recipe.getName()));
		}
	}

	/** The user's foods and recipes with those ids, and the foods of the recipes: always two queries. */
	private Available find(Set<Long> foodIds, Set<Long> recipeIds) {
		List<Recipe> recipes = recipeRepository.findByUserIdAndIdIn(currentUser.id(), recipeIds);
		Set<Long> allFoodIds = new HashSet<>(foodIds);
		recipes.forEach(recipe -> recipe.getIngredients().forEach(ingredient -> allFoodIds.add(ingredient.food().getId())));
		return new Available(
				foodRepository.findByUserIdAndIdIn(currentUser.id(), allFoodIds).stream()
						.collect(Collectors.toMap(Food::getId, Function.identity())),
				recipes.stream().collect(Collectors.toMap(Recipe::getId, Function.identity())));
	}

	private static Set<Long> foodIds(PlanDay day) {
		return day.getItems().stream().filter(item -> item.foodAmount() != null)
				.map(item -> item.foodAmount().food().getId()).collect(Collectors.toSet());
	}

	private static Set<Long> recipeIds(PlanDay day) {
		return day.getItems().stream().filter(item -> item.recipe() != null)
				.map(item -> item.recipe().getId()).collect(Collectors.toSet());
	}
}
