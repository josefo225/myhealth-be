package com.shk.myhealth.service;

import java.time.DayOfWeek;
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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.dto.request.PlanDayRequest;
import com.shk.myhealth.dto.request.PlanDayRequest.PlanMealRequest;
import com.shk.myhealth.dto.request.PlanItemRequest;
import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.dto.response.PlanResponse;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.Meal;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanDay;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Recipe;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.mapper.PlanMapper;
import com.shk.myhealth.repository.FoodRepository;
import com.shk.myhealth.repository.MealRepository;
import com.shk.myhealth.repository.PlanDayRepository;
import com.shk.myhealth.repository.RecipeRepository;

/**
 * The current user's weekly plan, saved one complete day at a time. Its values are always calculated from the foods,
 * so correcting a food or a recipe changes them.
 */
@Service
@Transactional(readOnly = true)
public class PlanService {

	private static final Logger log = LoggerFactory.getLogger(PlanService.class);

	private final PlanDayRepository planDayRepository;
	private final MealRepository mealRepository;
	private final FoodRepository foodRepository;
	private final RecipeRepository recipeRepository;
	private final PlanMapper planMapper;
	private final CurrentUser currentUser;

	public PlanService(PlanDayRepository planDayRepository, MealRepository mealRepository,
			FoodRepository foodRepository, RecipeRepository recipeRepository, PlanMapper planMapper,
			CurrentUser currentUser) {
		this.planDayRepository = planDayRepository;
		this.mealRepository = mealRepository;
		this.foodRepository = foodRepository;
		this.recipeRepository = recipeRepository;
		this.planMapper = planMapper;
		this.currentUser = currentUser;
	}

	private record Available(Map<Long, Food> foods, Map<Long, Recipe> recipes) {
	}

	public PlanResponse get() {
		List<Meal> meals = meals();
		Map<DayOfWeek, PlanDay> days = planDayRepository.findByUserId(currentUser.id()).stream()
				.collect(Collectors.toMap(PlanDay::getDay, Function.identity()));
		// Hibernate then finds them in the session, instead of asking for them in small groups.
		load(foodIds(days.values()), recipeIds(days.values()));
		return new PlanResponse(Stream.of(DayOfWeek.values()).map(day -> toResponse(day, days.get(day), meals)).toList());
	}

	/** Replaces the complete day, or saves it for the first time. */
	@Transactional
	public PlanDayResponse save(DayOfWeek day, PlanDayRequest request) {
		List<Meal> meals = meals();
		PlanDay saved = planDayRepository.findByUserIdAndDay(currentUser.id(), day).orElse(null);
		// The client must send the version it loaded (none for a new day); otherwise someone changed it meanwhile.
		if (!Objects.equals(saved == null ? null : saved.getVersion(), request.version())) {
			throw new ObjectOptimisticLockingFailureException(PlanDay.class, day);
		}
		PlanDay planDay = saved == null ? new PlanDay() : saved;
		List<PlanItem> items = items(request.meals(), meals, planDay);
		planDay.setUserId(currentUser.id());
		planDay.setDay(day);
		planDay.getItems().clear();
		planDay.getItems().addAll(items);
		// Flushes so the response carries the new version.
		planDay = planDayRepository.saveAndFlush(planDay);
		log.info("Plan day saved: id={}", planDay.getId());
		return toResponse(day, planDay, meals);
	}

	/** They are created with the profile. */
	private List<Meal> meals() {
		List<Meal> meals = mealRepository.findByUserIdOrderByPosition(currentUser.id());
		if (meals.isEmpty()) {
			throw new BusinessRuleException("plan.profileMissing", "The user has no profile yet", Map.of());
		}
		return meals;
	}

	/** @param planDay before the change: what it has can stay, also hidden */
	private List<PlanItem> items(List<PlanMealRequest> requests, List<Meal> meals, PlanDay planDay) {
		List<PlanItemRequest> all = requests.stream().flatMap(meal -> meal.items().stream()).toList();
		Available available = load(
				all.stream().map(PlanItemRequest::foodId).filter(Objects::nonNull).collect(Collectors.toSet()),
				all.stream().map(PlanItemRequest::recipeId).filter(Objects::nonNull).collect(Collectors.toSet()));
		Set<Long> currentFoods = foodIds(List.of(planDay));
		Set<Long> currentRecipes = recipeIds(List.of(planDay));
		Set<Long> usedMeals = new HashSet<>();
		List<PlanItem> items = new ArrayList<>();
		for (PlanMealRequest request : requests) {
			Meal meal = meals.stream().filter(option -> option.getId().equals(request.mealId())).findFirst()
					.orElseThrow(() -> new BusinessRuleException("meal.unknown", "The meal doesn't exist",
							Map.of("mealId", request.mealId())));
			if (!usedMeals.add(meal.getId())) {
				throw new BusinessRuleException("plan.mealRepeated", "The same meal is twice in the day",
						Map.of("mealId", meal.getId()));
			}
			int position = 0;
			for (PlanItemRequest item : request.items()) {
				Map<String, Object> where = Map.of("mealId", meal.getId(), "position", position++);
				checkFoodOrRecipe(item, where);
				if (item.foodId() != null) {
					FoodAmount amount = FoodAmounts.create("plan",
							new IngredientRequest(item.foodId(), item.amount(), item.portion()),
							available.foods().get(item.foodId()), currentFoods.contains(item.foodId()), where);
					items.add(new PlanItem(meal, amount, null, null));
				} else {
					items.add(new PlanItem(meal, null,
							recipe(item.recipeId(), available, currentRecipes), item.servings()));
				}
			}
		}
		return items;
	}

	private static void checkFoodOrRecipe(PlanItemRequest item, Map<String, Object> where) {
		boolean food = item.foodId() != null && item.recipeId() == null && item.servings() == null;
		boolean recipe = item.recipeId() != null && item.servings() != null && item.foodId() == null
				&& item.amount() == null && item.portion() == null;
		if (!food && !recipe) {
			throw new BusinessRuleException("plan.foodOrRecipe",
					"Each item is a food with its amount or portion, or a recipe with its servings", where);
		}
	}

	private static Recipe recipe(Long id, Available available, Set<Long> currentRecipes) {
		Recipe recipe = available.recipes().get(id);
		if (recipe == null) {
			throw new BusinessRuleException("recipe.unknown", "The recipe doesn't exist", Map.of("recipeId", id));
		}
		if (!recipe.isActive() && !currentRecipes.contains(id)) {
			throw new BusinessRuleException("plan.recipeHidden", "A hidden recipe can't be added",
					Map.of("recipeId", id, "recipeName", recipe.getName()));
		}
		return recipe;
	}

	/** The user's foods and recipes with those ids, and the foods of the recipes: always two queries. */
	private Available load(Set<Long> foodIds, Set<Long> recipeIds) {
		List<Recipe> recipes = recipeRepository.findByUserIdAndIdIn(currentUser.id(), recipeIds);
		Set<Long> allFoodIds = new HashSet<>(foodIds);
		recipes.forEach(recipe -> recipe.getIngredients().forEach(ingredient -> allFoodIds.add(ingredient.food().getId())));
		return new Available(
				foodRepository.findByUserIdAndIdIn(currentUser.id(), allFoodIds).stream()
						.collect(Collectors.toMap(Food::getId, Function.identity())),
				recipes.stream().collect(Collectors.toMap(Recipe::getId, Function.identity())));
	}

	private static Set<Long> foodIds(Collection<PlanDay> days) {
		return days.stream().flatMap(day -> day.getItems().stream()).filter(item -> item.foodAmount() != null)
				.map(item -> item.foodAmount().food().getId()).collect(Collectors.toSet());
	}

	private static Set<Long> recipeIds(Collection<PlanDay> days) {
		return days.stream().flatMap(day -> day.getItems().stream()).filter(item -> item.recipe() != null)
				.map(item -> item.recipe().getId()).collect(Collectors.toSet());
	}

	/** @param planDay {@code null} when it was never saved */
	private PlanDayResponse toResponse(DayOfWeek day, PlanDay planDay, List<Meal> meals) {
		List<PlanItem> items = planDay == null ? List.of() : planDay.getItems();
		return new PlanDayResponse(day, meals.stream().map(meal -> toResponse(meal, items)).toList(), total(items),
				planDay == null ? null : planDay.getVersion());
	}

	private PlanDayResponse.PlanMeal toResponse(Meal meal, List<PlanItem> dayItems) {
		List<PlanItem> items = dayItems.stream().filter(item -> item.meal().getId().equals(meal.getId())).toList();
		return new PlanDayResponse.PlanMeal(meal.getId(), meal.getName(), items.stream().map(
				item -> planMapper.toResponse(item, NutrientCalculator.rounded(NutrientCalculator.of(item)))).toList(),
				total(items));
	}

	private static Nutrients total(List<PlanItem> items) {
		return NutrientCalculator.rounded(
				items.stream().map(NutrientCalculator::of).reduce(NutrientCalculator.ZERO, NutrientCalculator::add));
	}
}
