package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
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
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.DayAnswerRequest;
import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayItemCreateRequest;
import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.dto.request.PlanItemRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.entity.DayAmount;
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
	private final ProfileRepository profileRepository;
	private final MealRepository mealRepository;
	private final PlanDayRepository planDayRepository;
	private final PlanItems planItems;
	private final DayMapper dayMapper;
	private final CurrentUser currentUser;

	public DayService(DayRecordRepository dayRecordRepository, DayItemRepository dayItemRepository,
			ProfileRepository profileRepository, MealRepository mealRepository, PlanDayRepository planDayRepository,
			PlanItems planItems, DayMapper dayMapper, CurrentUser currentUser) {
		this.dayRecordRepository = dayRecordRepository;
		this.dayItemRepository = dayItemRepository;
		this.profileRepository = profileRepository;
		this.mealRepository = mealRepository;
		this.planDayRepository = planDayRepository;
		this.planItems = planItems;
		this.dayMapper = dayMapper;
		this.currentUser = currentUser;
	}

	public DayResponse get(LocalDate date) {
		DayRecord day = find(date);
		List<DayItem> items = dayItemRepository.findByDayIdOrderById(day.getId());
		load(items);
		List<Meal> meals = mealRepository.findByUserIdOrderByPosition(currentUser.id());
		return new DayResponse(date, day.getActivityLevel(), isRecorded(items),
				meals.stream().map(meal -> toResponse(meal, items)).toList(), total(items));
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

	/** Replaces the planned items with the plan as it is now. Only while the day has no answers. */
	@Transactional
	public void copyPlan(LocalDate date) {
		// The lock makes two copies wait for each other, so the plan is never twice in the day.
		DayRecord day = dayRecordRepository.findWithLockByUserIdAndDate(currentUser.id(), date)
				.orElseThrow(() -> notFound(date));
		List<DayItem> items = dayItemRepository.findByDayIdOrderById(day.getId());
		if (isRecorded(items)) {
			throw new BusinessRuleException("day.alreadyRecorded",
					"The plan can't be copied again: something is confirmed, skipped or added", Map.of());
		}
		dayItemRepository.deleteAll(items);
		copyPlan(day);
		dayItemRepository.flush();
		log.info("Plan copied again: day={}", day.getId());
	}

	/** Adds something that wasn't planned, already confirmed. */
	@Transactional
	public void add(LocalDate date, DayItemCreateRequest request) {
		DayRecord day = find(date);
		Meal meal = PlanItems.meal(mealRepository.findByUserIdOrderByPosition(currentUser.id()), request.mealId());
		List<DayItem> items = dayItemRepository.findByDayIdOrderById(day.getId());
		if (items.stream().filter(item -> item.getPlanned() == null && item.getMeal().getId().equals(meal.getId()))
				.count() >= Limits.MAX_ADDED_ITEMS) {
			throw new BusinessRuleException("day.tooManyItems", "The meal has too many added items",
					Map.of("max", Limits.MAX_ADDED_ITEMS));
		}
		PlanItemRequest chosen = request.item();
		PlanItems.Available available = planItems.load(
				Stream.ofNullable(chosen.foodId()).collect(Collectors.toSet()),
				Stream.ofNullable(chosen.recipeId()).collect(Collectors.toSet()));
		DayItem item = create(day,
				PlanItems.create("day", meal, chosen, available, foodIds(items), recipeIds(items), Map.of()));
		confirm(item, item.getPlanned());
		item.setPlanned(null);
		log.info("Day item added: id={}", dayItemRepository.save(item).getId());
	}

	/** Confirms an item, changes its amount, skips it, or takes its answer back. */
	@Transactional
	public void answer(LocalDate date, Long id, DayAnswerRequest request) {
		DayItem item = find(date, id);
		checkVersion(item, request.version());
		if (request.status() == RecordStatus.CONFIRMED) {
			confirm(item, amount(item, request));
		} else {
			if (item.getPlanned() == null) {
				throw new BusinessRuleException("day.itemNotPlanned", "What the user added is deleted, not skipped",
						Map.of("id", id));
			}
			if (hasAmount(request)) {
				throw foodOrRecipe();
			}
			clear(item, request.status());
		}
		dayItemRepository.flush();
		log.info("Day item answered: id={}", id);
	}

	/**
	 * The same answer for several items: all of them, or none if there is an error. What already has an answer keeps it,
	 * so a quick tap on one of them before is never lost. Only taking the answers back changes them, and then the versions
	 * must be the last ones. What the user added always stays.
	 */
	@Transactional
	public void answerAll(LocalDate date, DayAnswersRequest request) {
		Map<Long, DayItem> items = dayItemRepository.findWithLockByDayIdOrderById(find(date).getId()).stream()
				.collect(Collectors.toMap(DayItem::getId, Function.identity()));
		load(items.values());
		for (DayAnswersRequest.ItemVersion answer : request.items()) {
			DayItem item = items.get(answer.id());
			if (item == null) {
				throw new ResourceNotFoundException("DayItem", answer.id());
			}
			boolean pending = item.getStatus() == RecordStatus.PENDING;
			if (request.status() == RecordStatus.PENDING) {
				if (!pending && item.getPlanned() != null) {
					checkVersion(item, answer.version());
					clear(item, RecordStatus.PENDING);
				}
			} else if (pending) {
				if (request.status() == RecordStatus.CONFIRMED) {
					confirm(item, item.getPlanned());
				} else {
					clear(item, RecordStatus.SKIPPED);
				}
			}
		}
		dayItemRepository.flush();
		log.info("Day items answered: ids={}", request.items().stream().map(DayAnswersRequest.ItemVersion::id).toList());
	}

	/** Only what the user added: what was planned is skipped. */
	@Transactional
	public void delete(LocalDate date, Long id, Long version) {
		DayItem item = find(date, id);
		checkVersion(item, version);
		if (item.getPlanned() != null) {
			throw new BusinessRuleException("day.itemPlanned", "What was planned is skipped, not deleted",
					Map.of("id", id));
		}
		dayItemRepository.delete(item);
		dayItemRepository.flush();
		log.info("Day item deleted: id={}", id);
	}

	private DayRecord find(LocalDate date) {
		return dayRecordRepository.findByUserIdAndDate(currentUser.id(), date).orElseThrow(() -> notFound(date));
	}

	private DayItem find(LocalDate date, Long id) {
		return dayItemRepository.findByIdAndDayUserIdAndDayDate(id, currentUser.id(), date)
				.orElseThrow(() -> new ResourceNotFoundException("DayItem", id));
	}

	private static ResourceNotFoundException notFound(LocalDate date) {
		return new ResourceNotFoundException("Day", date);
	}

	/** The client must send the version it loaded; otherwise someone changed the item meanwhile. */
	private static void checkVersion(DayItem item, Long version) {
		if (item.getVersion() != version) {
			throw new ObjectOptimisticLockingFailureException(DayItem.class, item.getId());
		}
	}

	private void copyPlan(DayRecord day) {
		planDayRepository.findByUserIdAndDay(currentUser.id(), day.getDate().getDayOfWeek()).ifPresent(
				plan -> dayItemRepository.saveAll(plan.getItems().stream().map(item -> create(day, item)).toList()));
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

	private static void clear(DayItem item, RecordStatus status) {
		item.setValues(null);
		item.setActual(null);
		item.setStatus(status);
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

	/** Opening a day isn't recording it: it needs some answer. What the user adds is always confirmed. */
	private static boolean isRecorded(List<DayItem> items) {
		return items.stream().anyMatch(item -> item.getStatus() != RecordStatus.PENDING);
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
