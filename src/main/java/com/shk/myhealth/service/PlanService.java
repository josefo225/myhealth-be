package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.PlanDayRequest;
import com.shk.myhealth.dto.request.PlanExerciseRequest;
import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.dto.response.PlanResponse;
import com.shk.myhealth.entity.Goal;
import com.shk.myhealth.entity.Meal;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanDay;
import com.shk.myhealth.entity.PlanExercise;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.mapper.PlanMapper;
import com.shk.myhealth.repository.GoalRepository;
import com.shk.myhealth.repository.MealRepository;
import com.shk.myhealth.repository.PlanDayRepository;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

/**
 * The current user's weekly plan, saved one complete day at a time. Its values are always calculated from the foods,
 * so correcting a food or a recipe changes them. The calories of its exercises use the last weight.
 */
@Service
@Transactional(readOnly = true)
public class PlanService {

	private static final Logger log = LoggerFactory.getLogger(PlanService.class);

	private final PlanDayRepository planDayRepository;
	private final MealRepository mealRepository;
	private final ProfileRepository profileRepository;
	private final WeightRepository weightRepository;
	private final GoalRepository goalRepository;
	private final PlanItems planItems;
	private final PlanMapper planMapper;
	private final CurrentUser currentUser;

	public PlanService(PlanDayRepository planDayRepository, MealRepository mealRepository,
			ProfileRepository profileRepository, WeightRepository weightRepository, GoalRepository goalRepository,
			PlanItems planItems, PlanMapper planMapper, CurrentUser currentUser) {
		this.planDayRepository = planDayRepository;
		this.mealRepository = mealRepository;
		this.profileRepository = profileRepository;
		this.weightRepository = weightRepository;
		this.goalRepository = goalRepository;
		this.planItems = planItems;
		this.planMapper = planMapper;
		this.currentUser = currentUser;
	}

	public PlanResponse get() {
		List<Meal> meals = meals();
		Map<DayOfWeek, PlanDay> days = planDayRepository.findByUserId(currentUser.id()).stream()
				.collect(Collectors.toMap(PlanDay::getDay, Function.identity()));
		planItems.load(days.values());
		Weight weight = lastWeight();
		BigDecimal kilos = weight == null ? null : weight.getKilos();
		// The meals are created with the profile, so it exists.
		Profile profile = profileRepository.findByUserId(currentUser.id()).orElseThrow();
		return new PlanResponse(
				Stream.of(DayOfWeek.values()).map(day -> toResponse(day, days.get(day), meals, kilos)).toList(),
				goalRepository.findFirstByUserIdOrderByStartDateDesc(currentUser.id()).map(Goal::getTargetKcal).orElse(null),
				kilos, weight == null ? null : weight.getDate(),
				CalorieCalculator.outsideStudyAge(profile, LocalDate.now(ZoneOffset.UTC)));
	}

	/** Replaces the complete day, or saves it for the first time. */
	@Transactional
	public PlanDayResponse save(DayOfWeek day, PlanDayRequest request) {
		List<Meal> meals = meals();
		PlanDay planDay = find(day);
		// The client must send the version it loaded (none for a new day); otherwise someone changed it meanwhile.
		if (!Objects.equals(planDay.getId() == null ? null : planDay.getVersion(), request.version())) {
			throw new ObjectOptimisticLockingFailureException(PlanDay.class, day);
		}
		planDay = replace(planDay, planItems.items(request.meals(), meals, planDay), exercises(request.exercises()));
		log.info("Plan day saved: id={}", planDay.getId());
		Weight weight = lastWeight();
		return toResponse(day, planDay, meals, weight == null ? null : weight.getKilos());
	}

	/** Replaces those days with a copy of the saved one: all of them, or none if there is an error. */
	@Transactional
	public void copy(DayOfWeek day, Set<DayOfWeek> targets) {
		if (targets.contains(day)) {
			throw new BusinessRuleException("plan.sameDay", "A day can't be copied to itself", Map.of("day", day));
		}
		meals();
		PlanDay source = find(day);
		planItems.load(List.of(source));
		List<Long> ids = new ArrayList<>();
		// Always in the order of the week, so two copies at once can't end up waiting for each other.
		for (DayOfWeek targetDay : new TreeSet<>(targets)) {
			PlanDay target = find(targetDay);
			PlanItems.checkCopy(source, target);
			ids.add(replace(target, source.getItems(), source.getExercises()).getId());
		}
		log.info("Plan day copied: id={}, to={}", source.getId(), ids);
	}

	/** The user's day, or a new one when it was never saved. */
	private PlanDay find(DayOfWeek day) {
		return planDayRepository.findByUserIdAndDay(currentUser.id(), day).orElseGet(() -> {
			PlanDay planDay = new PlanDay();
			planDay.setUserId(currentUser.id());
			planDay.setDay(day);
			return planDay;
		});
	}

	/** Flushes, so the day has its new version. */
	private PlanDay replace(PlanDay planDay, List<PlanItem> items, List<PlanExercise> exercises) {
		planDay.getItems().clear();
		planDay.getItems().addAll(items);
		planDay.getExercises().clear();
		planDay.getExercises().addAll(exercises);
		return planDayRepository.saveAndFlush(planDay);
	}

	private static List<PlanExercise> exercises(List<PlanExerciseRequest> requests) {
		return requests.stream().map(request -> new PlanExercise(request.exercise(),
				ExerciseService.level(request.exercise(), request.level()).name(), request.minutes())).toList();
	}

	/** {@code null} when the user has none. */
	private Weight lastWeight() {
		return weightRepository.findFirstByUserIdOrderByDateDesc(currentUser.id()).orElse(null);
	}

	/** They are created with the profile. */
	private List<Meal> meals() {
		List<Meal> meals = mealRepository.findByUserIdOrderByPosition(currentUser.id());
		if (meals.isEmpty()) {
			throw new BusinessRuleException("plan.profileMissing", "The user has no profile yet", Map.of());
		}
		return meals;
	}

	/**
	 * @param planDay {@code null} when it was never saved
	 * @param kilos   {@code null} when the user has no weight
	 */
	private PlanDayResponse toResponse(DayOfWeek day, PlanDay planDay, List<Meal> meals, BigDecimal kilos) {
		List<PlanItem> items = planDay == null ? List.of() : planDay.getItems();
		List<PlanExercise> exercises = planDay == null ? List.of() : planDay.getExercises();
		return new PlanDayResponse(day, meals.stream().map(meal -> toResponse(meal, items)).toList(), total(items),
				exercises.stream().map(exercise -> toResponse(exercise, kilos)).toList(), kcal(exercises, kilos),
				planDay == null ? null : planDay.getVersion());
	}

	private PlanDayResponse.PlanMeal toResponse(Meal meal, List<PlanItem> dayItems) {
		List<PlanItem> items = dayItems.stream().filter(item -> item.meal().getId().equals(meal.getId())).toList();
		return new PlanDayResponse.PlanMeal(meal.getId(), meal.getName(), items.stream().map(
				item -> planMapper.toResponse(item, NutrientCalculator.rounded(NutrientCalculator.of(item)))).toList(),
				total(items));
	}

	private static PlanDayResponse.DayExercise toResponse(PlanExercise exercise, BigDecimal kilos) {
		return new PlanDayResponse.DayExercise(exercise.exercise(), exercise.level(), exercise.minutes(),
				kcal(List.of(exercise), kilos));
	}

	/** Rounded at the end. {@code null} without a weight. */
	private static Integer kcal(List<PlanExercise> exercises, BigDecimal kilos) {
		return kilos == null ? null : CalorieCalculator.rounded(exercises.stream()
				.map(exercise -> CalorieCalculator.exercise(
						ExerciseService.level(exercise.exercise(), exercise.level()).met(), kilos, exercise.minutes()))
				.reduce(BigDecimal.ZERO, BigDecimal::add));
	}

	private static Nutrients total(List<PlanItem> items) {
		return NutrientCalculator.rounded(
				items.stream().map(NutrientCalculator::of).reduce(NutrientCalculator.ZERO, NutrientCalculator::add));
	}
}
