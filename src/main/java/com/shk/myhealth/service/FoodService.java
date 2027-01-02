package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.client.usda.UsdaFood;
import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.FoodActiveRequest;
import com.shk.myhealth.dto.request.FoodCreateRequest;
import com.shk.myhealth.dto.request.FoodUpdateRequest;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.FoodMapper;
import com.shk.myhealth.repository.DayItemRepository;
import com.shk.myhealth.repository.FoodRepository;
import com.shk.myhealth.repository.PlanDayRepository;
import com.shk.myhealth.repository.RecipeRepository;

/** The current user's foods. Their names can't repeat, ignoring case and accents, hidden ones included. */
@Service
@Transactional(readOnly = true)
public class FoodService {

	private static final Logger log = LoggerFactory.getLogger(FoodService.class);
	private static final BigDecimal HUNDRED = new BigDecimal("100");

	private final FoodRepository foodRepository;
	private final RecipeRepository recipeRepository;
	private final PlanDayRepository planDayRepository;
	private final DayItemRepository dayItemRepository;
	private final FoodMapper foodMapper;
	private final CurrentUser currentUser;

	public FoodService(FoodRepository foodRepository, RecipeRepository recipeRepository,
			PlanDayRepository planDayRepository, DayItemRepository dayItemRepository, FoodMapper foodMapper,
			CurrentUser currentUser) {
		this.foodRepository = foodRepository;
		this.recipeRepository = recipeRepository;
		this.planDayRepository = planDayRepository;
		this.dayItemRepository = dayItemRepository;
		this.foodMapper = foodMapper;
		this.currentUser = currentUser;
	}

	/**
	 * @param active {@code false} = only the hidden ones
	 * @param name   optional filter: part of the name, ignoring case and accents
	 */
	public Page<FoodResponse> list(boolean active, String name, Pageable pageable) {
		String search = name == null || name.isBlank() ? null : name.strip();
		return foodRepository.search(currentUser.id(), active, search, pageable).map(this::toResponse);
	}

	public FoodResponse get(Long id) {
		return toResponse(find(id));
	}

	@Transactional
	public FoodResponse create(FoodCreateRequest request) {
		checkValues(request.unit(), request.amount(), request.nutrients());
		checkPortions(request.portions());
		checkNameFree(request.name(), null);
		return save(foodMapper.toEntity(request));
	}

	/** @param name {@code null} = the USDA's name */
	@Transactional
	FoodResponse createFromUsda(UsdaFood usdaFood, String name) {
		checkNotSaved(usdaFood.fdcId());
		Food food = new Food();
		food.setName(name == null ? cut(usdaFood.name(), Limits.MAX_FOOD_NAME) : name);
		checkNameFree(food.getName(), null);
		food.setUnit(FoodUnit.G);
		food.setAmount(HUNDRED);
		food.setNutrients(usdaFood.per100());
		food.setPortions(new ArrayList<>(usdaFood.portions()));
		food.setFdcId(usdaFood.fdcId());
		food.setUsdaName(cut(usdaFood.name(), 500));
		return save(food);
	}

	/** The user can have each food of the USDA once. */
	void checkNotSaved(Long fdcId) {
		foodRepository.findByUserIdAndFdcId(currentUser.id(), fdcId).ifPresent(food -> {
			throw new BusinessRuleException("food.usdaTaken", "This food of the USDA is already saved",
					Map.of("id", food.getId(), "name", food.getName(), "active", food.isActive()));
		});
	}

	@Transactional
	public FoodResponse update(Long id, FoodUpdateRequest request) {
		Food food = find(id);
		checkVersion(food, request.version());
		if (food.getFdcId() == null) {
			checkValues(request.unit(), request.amount(), request.nutrients());
			checkUnit(food, request.unit());
		} else if (!sameValues(food, request)) {
			throw new BusinessRuleException("food.usdaValues",
					"In a food of the USDA, only the name and the portions can change", Map.of());
		}
		checkPortions(request.portions());
		checkNameFree(request.name(), id);
		foodMapper.update(request, food);
		// Flushes so the response carries the new version.
		FoodResponse response = toResponse(foodRepository.saveAndFlush(food));
		log.info("Food updated: id={}", id);
		return response;
	}

	@Transactional
	public FoodResponse changeActive(Long id, FoodActiveRequest request) {
		Food food = find(id);
		checkVersion(food, request.version());
		food.setActive(request.active());
		FoodResponse response = toResponse(foodRepository.saveAndFlush(food));
		log.info("Food {}: id={}", request.active() ? "shown" : "hidden", id);
		return response;
	}

	private FoodResponse save(Food food) {
		food.setUserId(currentUser.id());
		Food saved = foodRepository.save(food);
		log.info("Food created: id={}", saved.getId());
		return toResponse(saved);
	}

	private Food find(Long id) {
		return foodRepository.findByIdAndUserId(id, currentUser.id())
				.orElseThrow(() -> new ResourceNotFoundException("Food", id));
	}

	private FoodResponse toResponse(Food food) {
		return foodMapper.toResponse(food, NutrientCalculator.rounded(NutrientCalculator.of(food, HUNDRED)),
				food.getFdcId() == null ? null : new FoodResponse.UsdaSource(food.getFdcId(), food.getUsdaName()));
	}

	private void checkNameFree(String name, Long excludedId) {
		foodRepository.findSameName(currentUser.id(), name).stream().filter(food -> !food.getId().equals(excludedId))
				.findFirst().ifPresent(food -> {
					throw new BusinessRuleException("food.nameTaken", "There is already a food with this name",
							Map.of("id", food.getId(), "name", food.getName(), "active", food.isActive()));
				});
	}

	/** The client must send the version it loaded; otherwise someone changed it meanwhile. */
	private static void checkVersion(Food food, long version) {
		if (food.getVersion() != version) {
			throw new ObjectOptimisticLockingFailureException(Food.class, food.getId());
		}
	}

	/** The amounts of the recipes, the plan and the days are in the food's unit: 60 g would become 60 ml. */
	private void checkUnit(Food food, FoodUnit unit) {
		if (food.getUnit() != unit
				&& (recipeRepository.existsByUserIdAndIngredientsFoodId(currentUser.id(), food.getId())
						|| planDayRepository.existsByUserIdAndItemsFoodAmountFoodId(currentUser.id(), food.getId())
						|| dayItemRepository.existsByDayUserIdAndFoodId(currentUser.id(), food.getId()))) {
			throw new BusinessRuleException("food.unitInUse",
					"The unit can't change: some recipe, the weekly plan or some day has this food",
					Map.of("unit", food.getUnit()));
		}
	}

	/** Only typing mistakes: compared as value × 100 > limit × amount, so nothing is rounded. */
	private static void checkValues(FoodUnit unit, BigDecimal amount, Nutrients nutrients) {
		if (isOver(nutrients.kcal(), amount, Limits.MAX_KCAL_PER_100)) {
			throw new BusinessRuleException("food.kcalTooHigh", "Too many calories for that amount",
					Map.of("max", Limits.MAX_KCAL_PER_100, "unit", unit));
		}
		int max = unit == FoodUnit.G ? Limits.MAX_NUTRIENTS_PER_100_G : Limits.MAX_NUTRIENTS_PER_100_ML;
		if (isOver(nutrients.proteinGrams().add(nutrients.carbsGrams()).add(nutrients.fatGrams()), amount, max)) {
			throw new BusinessRuleException("food.nutrientsTooHigh",
					"The protein, carbohydrates and fat weigh too much for that amount", Map.of("max", max, "unit", unit));
		}
	}

	private static boolean isOver(BigDecimal value, BigDecimal amount, int maxPer100) {
		return value.multiply(HUNDRED).compareTo(amount.multiply(BigDecimal.valueOf(maxPer100))) > 0;
	}

	private static void checkPortions(List<Portion> portions) {
		TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		for (Portion portion : portions) {
			if (!names.add(portion.name())) {
				throw new BusinessRuleException("food.portionRepeated", "Two portions have the same name",
						Map.of("name", portion.name()));
			}
		}
	}

	private static boolean sameValues(Food food, FoodUpdateRequest request) {
		Nutrients saved = food.getNutrients();
		Nutrients sent = request.nutrients();
		return food.getUnit() == request.unit() && food.getAmount().compareTo(request.amount()) == 0
				&& saved.kcal().compareTo(sent.kcal()) == 0 && saved.proteinGrams().compareTo(sent.proteinGrams()) == 0
				&& saved.carbsGrams().compareTo(sent.carbsGrams()) == 0 && saved.fatGrams().compareTo(sent.fatGrams()) == 0;
	}

	private static String cut(String text, int max) {
		return text.length() <= max ? text : text.substring(0, max).strip();
	}
}
