package com.shk.myhealth.service;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.dto.request.RecipeActiveRequest;
import com.shk.myhealth.dto.request.RecipeCreateRequest;
import com.shk.myhealth.dto.request.RecipeUpdateRequest;
import com.shk.myhealth.dto.response.RecipeResponse;
import com.shk.myhealth.dto.response.RecipeSummaryResponse;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;
import com.shk.myhealth.entity.Recipe;
import com.shk.myhealth.entity.RecipeIngredient;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.RecipeMapper;
import com.shk.myhealth.repository.FoodRepository;
import com.shk.myhealth.repository.RecipeRepository;

/**
 * The current user's recipes. Their names can't repeat, ignoring case and accents, hidden ones included.
 * Their values are always calculated from the foods, so correcting a food changes them.
 */
@Service
@Transactional(readOnly = true)
public class RecipeService {

	private static final Logger log = LoggerFactory.getLogger(RecipeService.class);

	private final RecipeRepository recipeRepository;
	private final FoodRepository foodRepository;
	private final RecipeMapper recipeMapper;
	private final CurrentUser currentUser;

	public RecipeService(RecipeRepository recipeRepository, FoodRepository foodRepository, RecipeMapper recipeMapper,
			CurrentUser currentUser) {
		this.recipeRepository = recipeRepository;
		this.foodRepository = foodRepository;
		this.recipeMapper = recipeMapper;
		this.currentUser = currentUser;
	}

	/**
	 * @param active {@code false} = only the hidden ones
	 * @param name   optional filter: part of the name, ignoring case and accents
	 */
	public Page<RecipeSummaryResponse> list(boolean active, String name, Pageable pageable) {
		String search = name == null || name.isBlank() ? null : name.strip();
		return recipeRepository.search(currentUser.id(), active, search, pageable)
				.map(recipe -> recipeMapper.toSummary(recipe, perServing(recipe, total(recipe))));
	}

	public RecipeResponse get(Long id) {
		return toResponse(find(id));
	}

	@Transactional
	public RecipeResponse create(RecipeCreateRequest request) {
		checkNameFree(request.name(), null);
		Recipe recipe = recipeMapper.toEntity(request);
		recipe.setUserId(currentUser.id());
		recipe.setIngredients(ingredients(request.ingredients(), Set.of()));
		Recipe saved = recipeRepository.save(recipe);
		log.info("Recipe created: id={}", saved.getId());
		return toResponse(saved);
	}

	@Transactional
	public RecipeResponse update(Long id, RecipeUpdateRequest request) {
		Recipe recipe = find(id);
		checkVersion(recipe, request.version());
		checkNameFree(request.name(), id);
		Set<Long> currentFoods = recipe.getIngredients().stream().map(ingredient -> ingredient.food().getId())
				.collect(Collectors.toSet());
		List<RecipeIngredient> ingredients = ingredients(request.ingredients(), currentFoods);
		recipeMapper.update(request, recipe);
		recipe.getIngredients().clear();
		recipe.getIngredients().addAll(ingredients);
		// Flushes so the response carries the new version.
		RecipeResponse response = toResponse(recipeRepository.saveAndFlush(recipe));
		log.info("Recipe updated: id={}", id);
		return response;
	}

	@Transactional
	public RecipeResponse changeActive(Long id, RecipeActiveRequest request) {
		Recipe recipe = find(id);
		checkVersion(recipe, request.version());
		recipe.setActive(request.active());
		RecipeResponse response = toResponse(recipeRepository.saveAndFlush(recipe));
		log.info("Recipe {}: id={}", request.active() ? "shown" : "hidden", id);
		return response;
	}

	private Recipe find(Long id) {
		return recipeRepository.findByIdAndUserId(id, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Recipe", id));
	}

	/** The client must send the version it loaded; otherwise someone changed it meanwhile. */
	private static void checkVersion(Recipe recipe, long version) {
		if (recipe.getVersion() != version) {
			throw new ObjectOptimisticLockingFailureException(Recipe.class, recipe.getId());
		}
	}

	private void checkNameFree(String name, Long excludedId) {
		recipeRepository.findSameName(currentUser.id(), name).stream()
				.filter(recipe -> !recipe.getId().equals(excludedId)).findFirst().ifPresent(recipe -> {
					throw new BusinessRuleException("recipe.nameTaken", "There is already a recipe with this name",
							Map.of("id", recipe.getId(), "name", recipe.getName(), "active", recipe.isActive()));
				});
	}

	/** @param currentFoods the foods the recipe already has: they can stay, also hidden */
	private List<RecipeIngredient> ingredients(List<IngredientRequest> requests, Set<Long> currentFoods) {
		Set<Long> foodIds = requests.stream().map(IngredientRequest::foodId).collect(Collectors.toSet());
		Map<Long, Food> foods = foodRepository.findByUserIdAndIdIn(currentUser.id(), foodIds).stream()
				.collect(Collectors.toMap(Food::getId, Function.identity()));
		List<RecipeIngredient> ingredients = new ArrayList<>();
		for (IngredientRequest request : requests) {
			if ((request.amount() == null) == (request.portion() == null)) {
				throw new BusinessRuleException("recipe.amountOrPortion",
						"Each ingredient needs an amount or a portion, and not both", Map.of("position", ingredients.size()));
			}
			Food food = foods.get(request.foodId());
			if (food == null) {
				throw new BusinessRuleException("food.unknown", "The food doesn't exist",
						Map.of("foodId", request.foodId()));
			}
			if (!food.isActive() && !currentFoods.contains(food.getId())) {
				throw new BusinessRuleException("recipe.foodHidden", "A hidden food can't be added to a recipe",
						Map.of("foodId", food.getId(), "foodName", food.getName()));
			}
			ingredients.add(request.portion() == null ? new RecipeIngredient(food, request.amount(), null)
					: withPortion(food, request.portion()));
		}
		return ingredients;
	}

	/** The amount comes from the food's portion as it is now. */
	private static RecipeIngredient withPortion(Food food, IngredientPortion chosen) {
		Portion portion = food.getPortions().stream().filter(option -> option.name().equalsIgnoreCase(chosen.name()))
				.findFirst().orElseThrow(() -> new BusinessRuleException("recipe.portionUnknown",
						"The food doesn't have that portion",
						Map.of("foodId", food.getId(), "foodName", food.getName(), "portion", chosen.name())));
		return new RecipeIngredient(food, portion.amount().multiply(chosen.quantity()),
				new IngredientPortion(portion.name(), chosen.quantity()));
	}

	private RecipeResponse toResponse(Recipe recipe) {
		List<RecipeResponse.Ingredient> ingredients = recipe.getIngredients().stream()
				.map(ingredient -> recipeMapper.toResponse(ingredient,
						ingredient.amount().setScale(2, RoundingMode.HALF_UP), NutrientCalculator.rounded(values(ingredient))))
				.toList();
		Nutrients total = total(recipe);
		return recipeMapper.toResponse(recipe, ingredients, NutrientCalculator.rounded(total), perServing(recipe, total));
	}

	private static Nutrients values(RecipeIngredient ingredient) {
		return NutrientCalculator.of(ingredient.food(), ingredient.amount());
	}

	private static Nutrients total(Recipe recipe) {
		return recipe.getIngredients().stream().map(RecipeService::values)
				.reduce(NutrientCalculator.ZERO, NutrientCalculator::add);
	}

	/** @param total not rounded */
	private static Nutrients perServing(Recipe recipe, Nutrients total) {
		return NutrientCalculator.rounded(NutrientCalculator.divide(total, recipe.getServings()));
	}
}
