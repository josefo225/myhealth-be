package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.DayAnswerRequest;
import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayItemCreateRequest;
import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.entity.DayAmount;
import com.shk.myhealth.entity.DayExercise;
import com.shk.myhealth.entity.DayItem;
import com.shk.myhealth.entity.DayRecord;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.ItemValues;
import com.shk.myhealth.entity.Meal;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.DayMapper;
import com.shk.myhealth.repository.DayExerciseRepository;
import com.shk.myhealth.repository.DayItemRepository;
import com.shk.myhealth.repository.DayRecordRepository;
import com.shk.myhealth.repository.MealRepository;
import com.shk.myhealth.repository.PlanDayRepository;
import com.shk.myhealth.repository.ProfileRepository;

/**
 * The current user's daily record: what they really had. A day copies the plan when it is opened, and after that the plan
 * doesn't change it. Confirming an item saves its name and values, so the past stays as it was.
 */
@Service
@Transactional(readOnly = true)
public class DayService {

	private static final Logger log = LoggerFactory.getLogger(DayService.class);

	private final DayRecordRepository dayRecordRepository;
	private final DayItemRepository dayItemRepository;
	private final DayExerciseRepository dayExerciseRepository;
	private final ProfileRepository profileRepository;
	private final MealRepository mealRepository;
	private final PlanDayRepository planDayRepository;
	private final PlanItems planItems;
	private final DayExerciseService dayExerciseService;
	private final DayMapper dayMapper;
	private final CurrentUser currentUser;

	public DayService(DayRecordRepository dayRecordRepository, DayItemRepository dayItemRepository,
			DayExerciseRepository dayExerciseRepository, ProfileRepository profileRepository, MealRepository mealRepository,
			PlanDayRepository planDayRepository, PlanItems planItems, DayExerciseService dayExerciseService,
			DayMapper dayMapper, CurrentUser currentUser) {
		this.dayRecordRepository = dayRecordRepository;
		this.dayItemRepository = dayItemRepository;
		this.dayExerciseRepository = dayExerciseRepository;
		this.profileRepository = profileRepository;
		this.mealRepository = mealRepository;
		this.planDayRepository = planDayRepository;
		this.planItems = planItems;
		this.dayExerciseService = dayExerciseService;
		this.dayMapper = dayMapper;
		this.currentUser = currentUser;
	}

	public DayResponse get(LocalDate date) {
		DayRecord day = find(date);
		List<DayItem> items = dayItemRepository.findByDayIdOrderById(day.getId());
		load(items);
		List<Meal> meals = mealRepository.findByUserIdOrderByPosition(currentUser.id());
		List<DayExercise> exercises = dayExerciseRepository.findByDayIdOrderById(day.getId());
		// A day can't be opened without a profile, so it exists.
		Profile profile = profileRepository.findByUserId(currentUser.id()).orElseThrow();
		return new DayResponse(date, day.getActivityLevel(), isRecorded(items, exercises),
				meals.stream().map(meal -> toResponse(meal, items)).toList(), total(items),
				dayExerciseService.toResponse(exercises, date),
				day.getActiveKcal() == null ? DayExerciseService.total(exercises) : null,
				CalorieCalculator.outsideStudyAge(profile, date),
				new DayResponse.Watch(day.getActiveKcal(), day.getVersion()));
	}

	/**
	 * Saves the day with a copy of the plan, if it was never opened.
	 *
	 * @return whether it is new
	 */
	@Transactional
	public boolean open(LocalDate date) {
		DateRules.check("day", date);
		// The lock makes the user's openings wait for each other, so two at once can't both create the day.
		Profile profile = profileRepository.findWithLockByUserId(currentUser.id()).orElseThrow(
				() -> new BusinessRuleException("day.profileMissing", "The user has no profile yet", Map.of()));
		if (dayRecordRepository.existsByUserIdAndDate(currentUser.id(), date)) {
			return false;
		}
		DayRecord day = new DayRecord();
		day.setUserId(currentUser.id());
		day.setDate(date);
		day.setActivityLevel(profile.getActivityLevel());
		day = dayRecordRepository.save(day);
		copyPlan(day);
		log.info("Day opened: id={}", day.getId());
		return true;
	}

	/** Replaces what is planned with the plan as it is now. Only while the day has no answers. The watch stays. */
	@Transactional
	public void copyPlan(LocalDate date) {
		// The lock makes two copies wait for each other, so the plan is never twice in the day.
		DayRecord day = findToChange(date);
		List<DayItem> items = dayItemRepository.findByDayIdOrderById(day.getId());
		List<DayExercise> exercises = dayExerciseRepository.findByDayIdOrderById(day.getId());
		if (isRecorded(items, exercises)) {
			throw new BusinessRuleException("day.alreadyRecorded",
					"The plan can't be copied again: something is confirmed, skipped or added", Map.of());
		}
		dayItemRepository.deleteAll(items);
		dayExerciseRepository.deleteAll(exercises);
		copyPlan(day);
		dayItemRepository.flush();
		log.info("Plan copied again: day={}", day.getId());
	}

	/**
	 * Types, changes or removes the active calories of the user's watch.
	 *
	 * @param activeKcal {@code null} removes them
	 */
	@Transactional
	public void saveWatch(LocalDate date, Integer activeKcal, Long version) {
		DayRecord day = findToChange(date);
		if (day.getVersion() != version) {
			throw new ObjectOptimisticLockingFailureException(DayRecord.class, day.getId());
		}
		day.setActiveKcal(activeKcal);
		dayRecordRepository.flush();
		log.info("Day watch saved: day={}", day.getId());
	}

	/** Adds something that wasn't planned, already confirmed. */
	@Transactional
	public void add(LocalDate date, DayItemCreateRequest request) {
		DayRecord day = find(date);
		Meal meal = PlanItems.meal(mealRepository.findByUserIdOrderByPosition(currentUser.id()), request.mealId());
		List<DayItem> items = dayItemRepository.findByDayIdOrderById(day.getId());
		if (items.stream().filter(item -> !item.isPlanned() && item.getMeal().getId().equals(meal.getId()))
				.count() >= Limits.MAX_ADDED_ITEMS) {
			throw new BusinessRuleException("day.tooManyItems", "The meal has too many added items",
					Map.of("max", Limits.MAX_ADDED_ITEMS));
		}
		DayItem item = create(day,
				planItems.item("day", meal, request.item(), foodIds(items), recipeIds(items)));
		confirm(item, item.getPlanned());
		item.setPlanned(null);
		log.info("Day item added: id={}", dayItemRepository.save(item).getId());
	}

	/** Confirms an item, changes its amount, skips it, or takes its answer back. */
	@Transactional
	public void answer(LocalDate date, Long id, DayAnswerRequest request) {
		DayItem item = findToChange(date, id);
		DayAnswers.checkVersion(item, request.version());
		if (request.status() == RecordStatus.CONFIRMED) {
			confirm(item, amount(item, request));
		} else {
			if (hasAmount(request)) {
				throw foodOrRecipe();
			}
			DayAnswers.clear(item, request.status());
		}
		dayItemRepository.flush();
		log.info("Day item answered: id={}", id);
	}

	/** The same answer for several items: all of them, or none if there is an error. */
	@Transactional
	public void answerAll(LocalDate date, DayAnswersRequest request) {
		List<DayItem> items = dayItemRepository.findWithLockByDayIdOrderById(find(date).getId());
		load(items);
		DayAnswers.answerAll("DayItem", items, request, item -> confirm(item, item.getPlanned()));
		dayItemRepository.flush();
		log.info("Day items answered: ids={}", request.items().stream().map(DayAnswersRequest.ItemVersion::id).toList());
	}

	/** Only what the user added: what was planned is skipped. */
	@Transactional
	public void delete(LocalDate date, Long id, Long version) {
		DayItem item = findToChange(date, id);
		DayAnswers.checkDelete(item, version);
		dayItemRepository.delete(item);
		dayItemRepository.flush();
		log.info("Day item deleted: id={}", id);
	}

	private DayRecord find(LocalDate date) {
		return dayRecordRepository.findByUserIdAndDate(currentUser.id(), date).orElseThrow(() -> notFound(date));
	}

	private DayRecord findToChange(LocalDate date) {
		return dayRecordRepository.findWithLockByUserIdAndDate(currentUser.id(), date)
				.orElseThrow(() -> notFound(date));
	}

	private DayItem findToChange(LocalDate date, Long id) {
		return dayItemRepository.findWithLockByIdAndDayUserIdAndDayDate(id, currentUser.id(), date)
				.orElseThrow(() -> new ResourceNotFoundException("DayItem", id));
	}

	private static ResourceNotFoundException notFound(LocalDate date) {
		return new ResourceNotFoundException("Day", date);
	}

	private void copyPlan(DayRecord day) {
		planDayRepository.findByUserIdAndDay(currentUser.id(), day.getDate().getDayOfWeek()).ifPresent(plan -> {
			dayItemRepository.saveAll(plan.getItems().stream().map(item -> create(day, item)).toList());
			dayExerciseService.copy(day, plan.getExercises());
		});
	}

	/** A planned item, without an answer. */
	private static DayItem create(DayRecord day, PlanItem plan) {
		DayItem item = new DayItem();
		item.setDay(day);
		item.setMeal(plan.meal());
		item.setRecipe(plan.recipe());
		item.setStatus(RecordStatus.PENDING);
		if (plan.recipe() == null) {
			FoodAmount food = plan.foodAmount();
			item.setFood(food.food());
			item.setPlanned(new DayAmount(food.amount(), food.portion(), null));
		} else {
			item.setPlanned(new DayAmount(null, null, plan.servings()));
		}
		return item;
	}

	/** Saves the current name and values, or keeps the saved ones when it was already confirmed. */
	private static void confirm(DayItem item, DayAmount amount) {
		ItemValues values = NutrientCalculator.values(item);
		item.setValues(new ItemValues(values.name(), values.amount(), NutrientCalculator.toSave(values.nutrients())));
		item.setActual(amount);
		item.setStatus(RecordStatus.CONFIRMED);
	}

	/** What the user had: the planned amount when the request has none. */
	private static DayAmount amount(DayItem item, DayAnswerRequest request) {
		if (item.getPlanned() != null && !hasAmount(request)) {
			return item.getPlanned();
		}
		if (item.getRecipe() != null) {
			if (request.servings() == null || request.amount() != null || request.portion() != null) {
				throw foodOrRecipe();
			}
			return new DayAmount(null, null, request.servings());
		}
		if (request.servings() != null) {
			throw foodOrRecipe();
		}
		if (request.portion() != null && request.amount() == null) {
			DayAmount kept = keptPortion(item, request.portion());
			if (kept != null) {
				return kept;
			}
		}
		FoodAmount amount = FoodAmounts.create("day",
				new IngredientRequest(item.getFood().getId(), request.amount(), request.portion()), item.getFood(), true,
				Map.of());
		return new DayAmount(amount.amount(), amount.portion(), null);
	}

	/**
	 * The portion the item already has keeps its size, also when the food has changed it or doesn't have it now.
	 *
	 * @return {@code null} when it is another portion
	 */
	private static DayAmount keptPortion(DayItem item, IngredientPortion chosen) {
		return Stream.of(item.getActual(), item.getPlanned()).filter(Objects::nonNull)
				.filter(own -> own.portion() != null && own.portion().name().equalsIgnoreCase(chosen.name())).findFirst()
				.map(own -> {
					// Exact: the size of a portion has up to 2 decimals.
					BigDecimal size = own.amount().divide(own.portion().quantity(), 2, RoundingMode.HALF_UP);
					return new DayAmount(size.multiply(chosen.quantity()),
							new IngredientPortion(own.portion().name(), chosen.quantity()), null);
				}).orElse(null);
	}

	private static boolean hasAmount(DayAnswerRequest request) {
		return request.amount() != null || request.portion() != null || request.servings() != null;
	}

	private static BusinessRuleException foodOrRecipe() {
		return new BusinessRuleException("day.foodOrRecipe",
				"A food is confirmed with an amount or a portion, and a recipe with its servings", Map.of());
	}

	/** Their foods and recipes, always with two queries. */
	private void load(Collection<DayItem> items) {
		planItems.load(foodIds(items), recipeIds(items));
	}

	private static Set<Long> foodIds(Collection<DayItem> items) {
		return items.stream().filter(item -> item.getFood() != null).map(item -> item.getFood().getId())
				.collect(Collectors.toSet());
	}

	private static Set<Long> recipeIds(Collection<DayItem> items) {
		return items.stream().filter(item -> item.getRecipe() != null).map(item -> item.getRecipe().getId())
				.collect(Collectors.toSet());
	}

	/** Only the answers count, not the watch: its calories say nothing about what the user ate or did. */
	private static boolean isRecorded(List<DayItem> items, List<DayExercise> exercises) {
		return DayAnswers.isRecorded(items) || DayAnswers.isRecorded(exercises);
	}

	private DayResponse.DayMeal toResponse(Meal meal, List<DayItem> dayItems) {
		List<DayItem> items = dayItems.stream().filter(item -> item.getMeal().getId().equals(meal.getId())).toList();
		return new DayResponse.DayMeal(meal.getId(), meal.getName(),
				items.stream().map(item -> dayMapper.toResponse(item, NutrientCalculator.values(item).name(),
						NutrientCalculator.rounded(NutrientCalculator.of(item)))).toList(),
				total(items));
	}

	/** Only what is confirmed counts. */
	private static Nutrients total(List<DayItem> items) {
		return NutrientCalculator.rounded(items.stream().filter(item -> item.getStatus() == RecordStatus.CONFIRMED)
				.map(NutrientCalculator::of).reduce(NutrientCalculator.ZERO, NutrientCalculator::add));
	}
}
