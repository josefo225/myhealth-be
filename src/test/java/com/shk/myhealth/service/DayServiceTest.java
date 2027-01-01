package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.DayAnswerRequest;
import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayItemCreateRequest;
import com.shk.myhealth.dto.request.PlanItemRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.DayAmount;
import com.shk.myhealth.entity.DayExercise;
import com.shk.myhealth.entity.DayItem;
import com.shk.myhealth.entity.DayRecord;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Meal;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanDay;
import com.shk.myhealth.entity.PlanExercise;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Portion;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Recipe;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.DayMapper;
import com.shk.myhealth.repository.DayExerciseRepository;
import com.shk.myhealth.repository.DayItemRepository;
import com.shk.myhealth.repository.DayRecordRepository;
import com.shk.myhealth.repository.FoodRepository;
import com.shk.myhealth.repository.MealRepository;
import com.shk.myhealth.repository.PlanDayRepository;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.RecipeRepository;

/** The repository of the items is a list here, so each test reads the day after changing it. */
@ExtendWith(MockitoExtension.class)
class DayServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	/** A Tuesday. */
	private static final LocalDate DATE = LocalDate.of(2026, 1, 6);
	private static final PlanExercise RUN = new PlanExercise(Exercise.RUNNING, "KMH_10", 30);
	private static final IngredientPortion TWO_SLICES = new IngredientPortion("1 slice", BigDecimal.TWO);

	private final Meal breakfast = meal(1L, "BREAKFAST");
	private final Meal lunch = meal(2L, "LUNCH");
	/** 4 kcal per gram. Portion "1 slice" = 30 g. */
	private final Food bread = food(5L, "Bread", "400");
	/** 7 kcal per gram. */
	private final Food butter = food(6L, "Butter", "700");
	/** 100 g of bread for 2 servings: 200 kcal each. */
	private final Recipe toast = new Recipe();
	private final Profile profile = new Profile();
	private final DayRecord day = new DayRecord();
	private final PlanDay plan = new PlanDay();
	private final List<DayItem> items = new ArrayList<>();

	@Mock
	private DayRecordRepository dayRecordRepository;
	@Mock
	private DayItemRepository dayItemRepository;
	@Mock
	private DayExerciseRepository dayExerciseRepository;
	@Mock
	private DayExerciseService dayExerciseService;
	@Mock
	private ProfileRepository profileRepository;
	@Mock
	private MealRepository mealRepository;
	@Mock
	private PlanDayRepository planDayRepository;
	@Mock
	private FoodRepository foodRepository;
	@Mock
	private RecipeRepository recipeRepository;
	@Mock
	private CurrentUser currentUser;
	private DayService service;

	/** An opened Tuesday: for breakfast 2 slices of bread (240 kcal), and for lunch 1.5 toasts (300 kcal). */
	@BeforeEach
	void setUp() {
		service = new DayService(dayRecordRepository, dayItemRepository, dayExerciseRepository, profileRepository,
				mealRepository, planDayRepository, new PlanItems(foodRepository, recipeRepository, currentUser),
				dayExerciseService, Mappers.getMapper(DayMapper.class), currentUser);
		toast.setId(7L);
		toast.setName("Toast");
		toast.setServings(2);
		toast.setIngredients(new ArrayList<>(List.of(new FoodAmount(bread, new BigDecimal("100"), null))));
		profile.setActivityLevel(ActivityLevel.LIGHT_MOVEMENT);
		profile.setBirthDate(LocalDate.of(1990, 5, 20));
		lenient().when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
		plan.setExercises(List.of(RUN));
		plan.setItems(new ArrayList<>(List.of(
				new PlanItem(breakfast, new FoodAmount(bread, new BigDecimal("60"), TWO_SLICES), null, null),
				new PlanItem(lunch, null, toast, new BigDecimal("1.5")))));
		day.setId(1L);
		day.setDate(DATE);
		day.setActivityLevel(ActivityLevel.LIGHT_MOVEMENT);
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(profileRepository.findWithLockByUserId(USER_ID)).thenReturn(Optional.of(profile));
		lenient().when(mealRepository.findByUserIdOrderByPosition(USER_ID)).thenReturn(List.of(breakfast, lunch));
		lenient().when(planDayRepository.findByUserIdAndDay(USER_ID, DayOfWeek.TUESDAY)).thenReturn(Optional.of(plan));
		lenient().when(foodRepository.findByUserIdAndIdIn(eq(USER_ID), any())).thenAnswer(call -> {
			Collection<Long> ids = call.getArgument(1);
			return Stream.of(bread, butter).filter(food -> ids.contains(food.getId())).toList();
		});
		lenient().when(recipeRepository.findByUserIdAndIdIn(eq(USER_ID), any())).thenAnswer(call -> {
			Collection<Long> ids = call.getArgument(1);
			return ids.contains(toast.getId()) ? List.of(toast) : List.of();
		});
		lenient().when(dayRecordRepository.save(any())).thenAnswer(call -> call.getArgument(0));
		lenient().when(dayItemRepository.findByDayIdOrderById(1L)).thenAnswer(call -> List.copyOf(items));
		lenient().when(dayItemRepository.findWithLockByDayIdOrderById(1L)).thenAnswer(call -> List.copyOf(items));
		lenient().when(dayItemRepository.findWithLockByIdAndDayUserIdAndDayDate(any(), eq(USER_ID), eq(DATE)))
				.thenAnswer(call -> items.stream().filter(item -> item.getId().equals(call.getArgument(0))).findFirst());
		lenient().when(dayItemRepository.save(any())).thenAnswer(call -> save(call.getArgument(0)));
		lenient().when(dayItemRepository.saveAll(any())).thenAnswer(call -> {
			Collection<DayItem> saved = call.getArgument(0);
			saved.forEach(this::save);
			return List.copyOf(saved);
		});
		lenient().doAnswer(call -> items.removeAll(call.getArgument(0))).when(dayItemRepository).deleteAll(any());
		lenient().doAnswer(call -> items.remove(call.<DayItem>getArgument(0))).when(dayItemRepository).delete(any());

		service.open(DATE);
		lenient().when(dayRecordRepository.findByUserIdAndDate(USER_ID, DATE)).thenReturn(Optional.of(day));
		lenient().when(dayRecordRepository.findWithLockByUserIdAndDate(USER_ID, DATE)).thenReturn(Optional.of(day));
		items.forEach(item -> item.setDay(day));
	}

	@Test
	void anOpenedDayHasThePlanWithoutAnswers() {
		DayResponse response = service.get(DATE);

		assertThat(response.activityLevel()).isEqualTo(ActivityLevel.LIGHT_MOVEMENT);
		assertThat(response.recorded()).isFalse();
		assertThat(response.total().kcal()).isEqualByComparingTo("0");
		assertThat(response.meals()).extracting(DayResponse.DayMeal::name).containsExactly("BREAKFAST", "LUNCH");
		DayResponse.Item slices = item(1);
		assertThat(slices.status()).isEqualTo(RecordStatus.PENDING);
		assertThat(slices.planned()).isEqualTo(new DayResponse.Amount(new BigDecimal("60.00"), TWO_SLICES, null));
		assertThat(slices.actual()).isNull();
		assertThat(slices.nutrients().kcal()).isEqualByComparingTo("240");
		assertThat(item(2).planned()).isEqualTo(new DayResponse.Amount(null, null, new BigDecimal("1.5")));
		assertThat(item(2).nutrients().kcal()).isEqualByComparingTo("300");
	}

	@Test
	void openingAgainChangesNothing() {
		when(dayRecordRepository.existsByUserIdAndDate(USER_ID, DATE)).thenReturn(true);
		plan.getItems().clear();

		assertThat(service.open(DATE)).isFalse();
		assertThat(items).hasSize(2);
	}

	@Test
	void aFutureDayOrADayWithoutAProfileIsNotOpened() {
		LocalDate future = LocalDate.now(Limits.EARLIEST_ZONE).plusDays(1);
		assertRejected("day.futureDate", Map.of("date", future), () -> service.open(future));

		when(profileRepository.findWithLockByUserId(USER_ID)).thenReturn(Optional.empty());
		assertRejected("day.profileMissing", Map.of(), () -> service.open(DATE));
	}

	@Test
	void whatIsConfirmedNeverChanges() {
		confirm(1);
		confirm(2);
		assertThat(service.get(DATE).recorded()).isTrue();
		assertThat(service.get(DATE).total().kcal()).isEqualByComparingTo("540");

		correctEverything();

		assertThat(service.get(DATE).total().kcal()).isEqualByComparingTo("540");
		assertThat(item(1).food().name()).isEqualTo("Bread");
		assertThat(item(1).food().active()).isFalse();
		assertThat(item(1).actual()).isEqualTo(new DayResponse.Amount(new BigDecimal("60.00"), TWO_SLICES, null));
		assertThat(item(2).recipe().name()).isEqualTo("Toast");
	}

	@Test
	void whatIsPendingHasTheCurrentValuesAndCanAlwaysBeConfirmed() {
		correctEverything();

		assertThat(item(1).food().name()).isEqualTo("New bread");
		assertThat(item(1).nutrients().kcal()).isEqualByComparingTo("60");
		confirm(1);
		confirm(2);
		assertThat(item(1).actual().amount()).isEqualByComparingTo("60");
		assertThat(item(2).recipe().name()).isEqualTo("New toast");
		// 60 g of bread at 1 kcal, and 1.5 of the 4 servings of 100 g.
		assertThat(service.get(DATE).total().kcal()).isEqualByComparingTo("97.5");
	}

	@Test
	void changingOnlyTheAmountUsesTheSavedValuesAndTakingItBackTheCurrentOnes() {
		confirm(1);
		correctEverything();

		service.answer(DATE, 1L, amount("30"));
		assertThat(item(1).nutrients().kcal()).isEqualByComparingTo("120");
		assertThat(item(1).planned().amount()).isEqualByComparingTo("60");

		service.answer(DATE, 1L, answer(RecordStatus.PENDING));
		assertThat(item(1).actual()).isNull();
		assertThat(service.get(DATE).recorded()).isFalse();
		confirm(1);
		assertThat(item(1).nutrients().kcal()).isEqualByComparingTo("60");
	}

	@Test
	void thePortionOfAnItemKeepsItsSize() {
		// The food has changed it, and then removed it.
		for (List<Portion> portions : List.of(List.of(new Portion("1 slice", new BigDecimal("40"))),
				List.<Portion>of())) {
			bread.setPortions(portions);
			service.answer(DATE, 1L, portion("1 SLICE", "1.5"));
			assertThat(item(1).actual()).isEqualTo(new DayResponse.Amount(new BigDecimal("45.00"),
					new IngredientPortion("1 slice", new BigDecimal("1.5")), null));
		}
		// Another portion is the food's current one.
		bread.setPortions(List.of(new Portion("1 loaf", new BigDecimal("500"))));
		service.answer(DATE, 1L, portion("1 loaf", "1"));
		assertThat(item(1).actual().amount()).isEqualByComparingTo("500");
		assertRejected("day.portionUnknown", Map.of("foodId", 5L, "foodName", "Bread", "portion", "1 cup"),
				() -> service.answer(DATE, 1L, portion("1 cup", "1")));
	}

	@Test
	void anAmountMustBeOfItsKindAndOnlyToConfirm() {
		DayAnswerRequest servings = new DayAnswerRequest(RecordStatus.CONFIRMED, null, null, BigDecimal.ONE, 0L);
		DayAnswerRequest skipped = new DayAnswerRequest(RecordStatus.SKIPPED, BigDecimal.ONE, null, null, 0L);
		DayAnswerRequest both = new DayAnswerRequest(RecordStatus.CONFIRMED, BigDecimal.ONE, TWO_SLICES, null, 0L);

		assertRejected("day.foodOrRecipe", Map.of(), () -> service.answer(DATE, 1L, servings));
		assertRejected("day.foodOrRecipe", Map.of(), () -> service.answer(DATE, 1L, skipped));
		assertRejected("day.foodOrRecipe", Map.of(), () -> service.answer(DATE, 2L, amount("1")));
		assertRejected("day.amountOrPortion", Map.of(), () -> service.answer(DATE, 1L, both));
		service.answer(DATE, 2L, servings);
		assertThat(item(2).nutrients().kcal()).isEqualByComparingTo("200");
	}

	@Test
	void aSkippedItemDoesNotCount() {
		confirm(1);
		service.answer(DATE, 1L, answer(RecordStatus.SKIPPED));

		assertThat(item(1).status()).isEqualTo(RecordStatus.SKIPPED);
		assertThat(item(1).actual()).isNull();
		assertThat(service.get(DATE).recorded()).isTrue();
		assertThat(service.get(DATE).total().kcal()).isEqualByComparingTo("0");
	}

	@Test
	void anOldVersionIsAConflict() {
		items.get(0).setVersion(1);

		assertConflict(() -> confirm(1));
		assertThatThrownBy(() -> service.answer(DATE, 9L, answer(RecordStatus.SKIPPED)))
				.isInstanceOf(ResourceNotFoundException.class).extracting("code").isEqualTo("dayItem.notFound");
	}

	@Test
	void severalAnswersKeepTheOnesAlreadyGiven() {
		service.answer(DATE, 1L, amount("30"));
		items.get(0).setVersion(1);

		// The client still has the first item as pending.
		service.answerAll(DATE, all(RecordStatus.CONFIRMED));
		assertThat(item(1).actual().amount()).isEqualByComparingTo("30");
		assertThat(item(2).status()).isEqualTo(RecordStatus.CONFIRMED);

		service.answerAll(DATE, all(RecordStatus.SKIPPED));
		assertThat(items).extracting(DayItem::getStatus).containsOnly(RecordStatus.CONFIRMED);
	}

	@Test
	void takingSeveralAnswersBackNeedsTheirLastVersions() {
		service.answerAll(DATE, all(RecordStatus.SKIPPED));
		add(meal(1L), "10");
		service.answerAll(DATE, all(RecordStatus.PENDING));

		assertThat(items).extracting(DayItem::getStatus)
				.containsExactly(RecordStatus.PENDING, RecordStatus.PENDING, RecordStatus.CONFIRMED);

		confirm(1);
		items.get(0).setVersion(1);
		assertConflict(() -> service.answerAll(DATE, all(RecordStatus.PENDING)));
		assertThatThrownBy(() -> service.answerAll(DATE, new DayAnswersRequest(RecordStatus.CONFIRMED,
				List.of(new DayAnswersRequest.ItemVersion(9L, 0L))))).isInstanceOf(ResourceNotFoundException.class);
	}

	@Test
	void whatIsAddedIsConfirmedAndCanOnlyBeDeleted() {
		add(lunch, "10");

		DayResponse.Item added = item(3);
		assertThat(added.status()).isEqualTo(RecordStatus.CONFIRMED);
		assertThat(added.planned()).isNull();
		assertThat(added.nutrients().kcal()).isEqualByComparingTo("70");
		assertThat(service.get(DATE).recorded()).isTrue();
		service.answer(DATE, 3L, amount("20"));
		assertThat(item(3).nutrients().kcal()).isEqualByComparingTo("140");

		assertRejected("day.itemNotPlanned", Map.of("id", 3L),
				() -> service.answer(DATE, 3L, answer(RecordStatus.SKIPPED)));
		assertRejected("day.amountOrPortion", Map.of(), () -> confirm(3));
		assertRejected("day.itemPlanned", Map.of("id", 1L), () -> service.delete(DATE, 1L, 0L));
		assertConflict(() -> service.delete(DATE, 3L, 1L));
		service.delete(DATE, 3L, 0L);
		assertThat(items).hasSize(2);
		assertThat(service.get(DATE).recorded()).isFalse();
	}

	@Test
	void whatIsHiddenIsOnlyAddedToADayThatHasIt() {
		bread.setActive(false);
		butter.setActive(false);

		add(5L, lunch, "10");
		assertRejected("day.foodHidden", Map.of("foodId", 6L, "foodName", "Butter"), () -> add(lunch, "10"));
		assertRejected("food.unknown", Map.of("foodId", 9L), () -> add(9L, lunch, "10"));
		assertRejected("meal.unknown", Map.of("mealId", 9L), () -> add(meal(9L), "10"));
	}

	@Test
	void theAddedItemsOfAMealHaveALimit() {
		for (int i = 0; i < Limits.MAX_ADDED_ITEMS; i++) {
			add(lunch, "10");
		}

		assertRejected("day.tooManyItems", Map.of("max", Limits.MAX_ADDED_ITEMS), () -> add(lunch, "10"));
		add(breakfast, "10");
	}

	@Test
	void thePlanIsCopiedAgainOnlyWithoutAnswers() {
		plan.setItems(List.of(new PlanItem(lunch, new FoodAmount(butter, BigDecimal.TEN, null), null, null)));
		confirm(1);
		assertRejected("day.alreadyRecorded", Map.of(), () -> service.copyPlan(DATE));
		verify(dayItemRepository, never()).deleteAll(any());

		service.answer(DATE, 1L, answer(RecordStatus.PENDING));
		service.copyPlan(DATE);

		assertThat(service.get(DATE).meals()).extracting(meal -> meal.items().size()).containsExactly(0, 1);
		assertThat(items).extracting(item -> item.getFood().getName()).containsExactly("Butter");
	}

	@Test
	void theExercisesOfThePlanAreCopiedWithTheMeals() {
		verify(dayExerciseService).copy(any(), eq(List.of(RUN)));
		DayExercise run = exercise(RecordStatus.PENDING);
		when(dayExerciseRepository.findByDayIdOrderById(1L)).thenReturn(List.of(run));

		service.copyPlan(DATE);

		verify(dayExerciseRepository).deleteAll(List.of(run));
		verify(dayExerciseService).copy(day, List.of(RUN));
	}

	@Test
	void anAnsweredExerciseRecordsTheDay() {
		List<DayExercise> exercises = List.of(exercise(RecordStatus.SKIPPED));
		when(dayExerciseRepository.findByDayIdOrderById(1L)).thenReturn(exercises);

		assertThat(service.get(DATE).recorded()).isTrue();
		assertRejected("day.alreadyRecorded", Map.of(), () -> service.copyPlan(DATE));
	}

	@Test
	void theWatchReplacesTheExercisesAndDoesNotRecordTheDay() {
		assertThat(service.get(DATE).exerciseKcal()).isZero();

		service.saveWatch(DATE, 650, 0L);

		DayResponse response = service.get(DATE);
		assertThat(response.watch()).isEqualTo(new DayResponse.Watch(650, 0));
		assertThat(response.exerciseKcal()).isNull();
		assertThat(response.recorded()).isFalse();
		// The plan can still be copied, and the watch stays.
		service.copyPlan(DATE);
		assertThat(service.get(DATE).watch().activeKcal()).isEqualTo(650);

		service.saveWatch(DATE, null, 0L);
		assertThat(service.get(DATE).watch().activeKcal()).isNull();
		assertThat(service.get(DATE).exerciseKcal()).isZero();
	}

	@Test
	void theWatchHasItsVersion() {
		day.setVersion(1);

		assertConflict(() -> service.saveWatch(DATE, 650, 0L));
		assertThat(day.getActiveKcal()).isNull();
	}

	@Test
	void theAgeOfTheEstimatesIsTheOneOfThatDay() {
		assertThat(service.get(DATE).outsideStudyAge()).isFalse();
		profile.setBirthDate(DATE.minusYears(60));
		assertThat(service.get(DATE).outsideStudyAge()).isTrue();
	}

	@Test
	void aDayNeverOpenedIsNotFound() {
		LocalDate other = DATE.minusDays(1);

		assertThatThrownBy(() -> service.get(other)).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code", "args").containsExactly("day.notFound", Map.of("id", other));
	}

	private static DayExercise exercise(RecordStatus status) {
		DayExercise exercise = new DayExercise();
		exercise.setStatus(status);
		return exercise;
	}

	/** Renames, hides and corrects the food and the recipe, and removes the portion. */
	private void correctEverything() {
		bread.setName("New bread");
		bread.setActive(false);
		bread.setNutrients(new Nutrients(new BigDecimal("100"), BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));
		bread.setPortions(List.of());
		toast.setName("New toast");
		toast.setActive(false);
		toast.setServings(4);
	}

	private DayItem save(DayItem item) {
		item.setId(items.isEmpty() ? 1L : items.getLast().getId() + 1);
		items.add(item);
		return item;
	}

	private DayResponse.Item item(long id) {
		return service.get(DATE).meals().stream().flatMap(meal -> meal.items().stream())
				.filter(item -> item.id() == id).findFirst().orElseThrow();
	}

	private void confirm(long id) {
		service.answer(DATE, id, answer(RecordStatus.CONFIRMED));
	}

	private void add(Meal meal, String grams) {
		add(6L, meal, grams);
	}

	private void add(Long foodId, Meal meal, String grams) {
		service.add(DATE, new DayItemCreateRequest(meal.getId(),
				new PlanItemRequest(foodId, new BigDecimal(grams), null, null, null)));
	}

	/** With the first version of every item. */
	private DayAnswersRequest all(RecordStatus status) {
		return new DayAnswersRequest(status,
				items.stream().map(item -> new DayAnswersRequest.ItemVersion(item.getId(), 0L)).toList());
	}

	private static DayAnswerRequest answer(RecordStatus status) {
		return new DayAnswerRequest(status, null, null, null, 0L);
	}

	private static DayAnswerRequest amount(String amount) {
		return new DayAnswerRequest(RecordStatus.CONFIRMED, new BigDecimal(amount), null, null, 0L);
	}

	private static DayAnswerRequest portion(String name, String quantity) {
		return new DayAnswerRequest(RecordStatus.CONFIRMED, null, new IngredientPortion(name, new BigDecimal(quantity)),
				null, 0L);
	}

	private static void assertRejected(String code, Map<String, Object> args, Runnable action) {
		assertThatThrownBy(action::run).isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly(code, args);
	}

	private static void assertConflict(Runnable action) {
		assertThatThrownBy(action::run).isInstanceOf(ObjectOptimisticLockingFailureException.class);
	}

	private static Meal meal(Long id) {
		return meal(id, "OTHER");
	}

	private static Meal meal(Long id, String name) {
		Meal meal = new Meal();
		meal.setId(id);
		meal.setName(name);
		return meal;
	}

	private static Food food(Long id, String name, String kcal) {
		Food food = new Food();
		food.setId(id);
		food.setName(name);
		food.setUnit(FoodUnit.G);
		food.setAmount(new BigDecimal("100"));
		food.setNutrients(new Nutrients(new BigDecimal(kcal), BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));
		food.setPortions(List.of(new Portion("1 slice", new BigDecimal("30"))));
		return food;
	}
}
