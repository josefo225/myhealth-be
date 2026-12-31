package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.PlanDayRequest;
import com.shk.myhealth.dto.request.PlanDayRequest.PlanMealRequest;
import com.shk.myhealth.dto.request.PlanExerciseRequest;
import com.shk.myhealth.dto.request.PlanItemRequest;
import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.dto.response.PlanResponse;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodAmount;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.Goal;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Meal;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanDay;
import com.shk.myhealth.entity.PlanExercise;
import com.shk.myhealth.entity.PlanItem;
import com.shk.myhealth.entity.Portion;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Recipe;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.mapper.PlanMapper;
import com.shk.myhealth.repository.FoodRepository;
import com.shk.myhealth.repository.GoalRepository;
import com.shk.myhealth.repository.MealRepository;
import com.shk.myhealth.repository.PlanDayRepository;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.RecipeRepository;
import com.shk.myhealth.repository.WeightRepository;

@ExtendWith(MockitoExtension.class)
class PlanServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final PlanExercise RUN = new PlanExercise(Exercise.RUNNING, "KMH_10", 30);
	private static final PlanExercise STROLL = new PlanExercise(Exercise.WALKING, "SLOW", 1);

	private final Meal breakfast = meal(1L, "BREAKFAST");
	private final Meal lunch = meal(2L, "LUNCH");
	/** 4 kcal per gram. Portion "1 slice" = 30 g. */
	private final Food bread = food(5L, "Bread", "400");
	/** 7 kcal per gram. */
	private final Food butter = food(6L, "Butter", "700");
	/** 100 g of bread for 2 servings: 200 kcal each. */
	private final Recipe toast = recipe(7L, "Toast");
	private final Recipe soup = recipe(8L, "Soup");

	@Captor
	private ArgumentCaptor<PlanDay> saved;
	@Mock
	private PlanDayRepository repository;
	@Mock
	private MealRepository mealRepository;
	@Mock
	private FoodRepository foodRepository;
	@Mock
	private RecipeRepository recipeRepository;
	@Mock
	private ProfileRepository profileRepository;
	@Mock
	private WeightRepository weightRepository;
	@Mock
	private GoalRepository goalRepository;
	@Mock
	private CurrentUser currentUser;
	private PlanService service;

	@BeforeEach
	void setUp() {
		service = new PlanService(repository, mealRepository, profileRepository, weightRepository, goalRepository,
				new PlanItems(foodRepository, recipeRepository, currentUser), Mappers.getMapper(PlanMapper.class),
				currentUser);
		Profile profile = new Profile();
		profile.setBirthDate(LocalDate.now(ZoneOffset.UTC).minusYears(30));
		lenient().when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(mealRepository.findByUserIdOrderByPosition(USER_ID)).thenReturn(List.of(breakfast, lunch));
		lenient().when(foodRepository.findByUserIdAndIdIn(eq(USER_ID), any())).thenAnswer(call -> {
			Collection<Long> ids = call.getArgument(1);
			return Stream.of(bread, butter).filter(food -> ids.contains(food.getId())).toList();
		});
		lenient().when(recipeRepository.findByUserIdAndIdIn(eq(USER_ID), any())).thenAnswer(call -> {
			Collection<Long> ids = call.getArgument(1);
			return Stream.of(toast, soup).filter(recipe -> ids.contains(recipe.getId())).toList();
		});
		lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void theWeekHasTheSevenDaysAndAllTheMeals() {
		when(repository.findByUserId(USER_ID)).thenReturn(List.of(tuesday()));

		List<PlanDayResponse> days = service.get().days();

		assertThat(days).extracting(PlanDayResponse::day).containsExactly(DayOfWeek.values());
		assertThat(days).extracting(PlanDayResponse::version).containsExactly(null, 3L, null, null, null, null, null);
		assertThat(days.get(0).meals()).extracting(PlanDayResponse.PlanMeal::name).containsExactly("BREAKFAST", "LUNCH");
		assertThat(days.get(0).total().kcal()).isEqualByComparingTo("0");
		// 30 g of bread, and 1.5 servings of toast.
		assertThat(days.get(1).meals()).extracting(meal -> meal.total().kcal())
				.containsExactly(new BigDecimal("120.0"), new BigDecimal("300.0"));
		assertThat(days.get(1).total().kcal()).isEqualTo(new BigDecimal("420.0"));
	}

	@Test
	void theFirstSaveOfADayCreatesIt() {
		PlanDayResponse day = service.save(DayOfWeek.MONDAY, new PlanDayRequest(List.of(
				meal(2L, servings(7L, "0.5")), meal(1L, portion(5L, "1 SLICE", "1.5"), amount(6L, "10"))), List.of(), null));

		// The meals come in their order, not in the one of the request.
		assertThat(day.meals()).extracting(meal -> meal.items().size()).containsExactly(2, 1);
		PlanDayResponse.Item slices = day.meals().get(0).items().get(0);
		assertThat(slices.amount()).isEqualByComparingTo("45");
		assertThat(slices.portion()).isEqualTo(new IngredientPortion("1 slice", new BigDecimal("1.5")));
		assertThat(day.meals().get(1).items().get(0).nutrients().kcal()).isEqualByComparingTo("100");
		assertThat(day.meals()).extracting(meal -> meal.total().kcal().intValue()).containsExactly(250, 100);
		assertThat(day.total().kcal()).isEqualByComparingTo("350");
		verify(repository).saveAndFlush(argThat(
				saved -> saved.getUserId() == USER_ID && saved.getDay() == DayOfWeek.MONDAY && saved.getItems().size() == 3));
	}

	@Test
	void theTotalsAreRoundedAtTheEnd() {
		// 0.01 g of bread is 0.04 kcal: rounded one by one, three would be 0.0.
		FoodAmount little = new FoodAmount(bread, new BigDecimal("0.01"), null);
		PlanDay day = tuesday();
		day.setItems(List.of(new PlanItem(breakfast, little, null, null), new PlanItem(breakfast, little, null, null),
				new PlanItem(lunch, little, null, null)));
		when(repository.findByUserId(USER_ID)).thenReturn(List.of(day));

		PlanDayResponse response = service.get().days().get(1);

		assertThat(response.meals().get(0).total().kcal()).isEqualTo(new BigDecimal("0.1"));
		assertThat(response.meals().get(1).total().kcal()).isEqualTo(new BigDecimal("0.0"));
		assertThat(response.total().kcal()).isEqualTo(new BigDecimal("0.1"));
	}

	@Test
	void aSaveReplacesTheCompleteDayWhichCanBeEmpty() {
		PlanDay tuesday = found(tuesday());

		assertThat(service.save(DayOfWeek.TUESDAY, new PlanDayRequest(List.of(), List.of(), 3L)).total().kcal())
				.isEqualByComparingTo("0");
		assertThat(tuesday.getItems()).isEmpty();
	}

	@Test
	void anOldVersionIsAConflict() {
		found(tuesday());
		assertConflict(DayOfWeek.TUESDAY, 2L);
		assertConflict(DayOfWeek.TUESDAY, null);
		// Never saved.
		assertConflict(DayOfWeek.MONDAY, 0L);
	}

	@Test
	void whatIsHiddenCanStayButNotBeAdded() {
		found(tuesday());
		Stream.of(bread, butter).forEach(food -> food.setActive(false));
		Stream.of(toast, soup).forEach(recipe -> recipe.setActive(false));

		PlanDayResponse day = service.save(DayOfWeek.TUESDAY, new PlanDayRequest(
				List.of(meal(1L, servings(7L, "2")), meal(2L, amount(5L, "1"))), List.of(), 3L));
		assertThat(day.meals().get(0).items().get(0).recipe().active()).isFalse();

		assertRejected("plan.foodHidden", Map.of("foodId", 6L, "foodName", "Butter"), meal(1L, amount(6L, "1")));
		assertRejected("plan.recipeHidden", Map.of("recipeId", 8L, "recipeName", "Soup"), meal(1L, servings(8L, "1")));
	}

	@Test
	void whatTheUserDoesNotHaveIsUnknown() {
		assertRejected("meal.unknown", Map.of("mealId", 9L), meal(9L));
		assertRejected("food.unknown", Map.of("foodId", 9L), meal(1L, amount(9L, "1")));
		assertRejected("recipe.unknown", Map.of("recipeId", 9L), meal(1L, servings(9L, "1")));
		assertRejected("plan.portionUnknown", Map.of("foodId", 5L, "foodName", "Bread", "portion", "1 loaf"),
				meal(1L, portion(5L, "1 loaf", "1")));
	}

	@Test
	void anItemIsAFoodOrARecipe() {
		Map<String, Object> second = Map.of("mealId", 1L, "position", 1);
		BigDecimal one = BigDecimal.ONE;

		for (PlanItemRequest wrong : List.of(new PlanItemRequest(null, null, null, null, null),
				new PlanItemRequest(5L, one, null, 7L, one), new PlanItemRequest(5L, one, null, null, one),
				new PlanItemRequest(null, one, null, 7L, one), new PlanItemRequest(null, null, null, 7L, null))) {
			assertRejected("plan.foodOrRecipe", second, meal(1L, amount(5L, "1"), wrong));
		}
		assertRejected("plan.amountOrPortion", second,
				meal(1L, amount(5L, "1"), new PlanItemRequest(5L, null, null, null, null)));
	}

	@Test
	void aMealCanNotBeTwice() {
		assertRejected("plan.mealRepeated", Map.of("mealId", 1L), meal(1L), meal(1L));
	}

	@Test
	void thePlanNeedsAProfile() {
		when(mealRepository.findByUserIdOrderByPosition(USER_ID)).thenReturn(List.of());

		assertThatThrownBy(service::get).isInstanceOf(BusinessRuleException.class)
				.extracting("code").isEqualTo("plan.profileMissing");
		assertRejected("plan.profileMissing", Map.of(), meal(1L));
	}

	@Test
	void theExercisesUseTheLastWeight() {
		weighs("80.00");
		Goal goal = new Goal();
		goal.setTargetKcal(1950);
		when(goalRepository.findFirstByUserIdOrderByStartDateDesc(USER_ID)).thenReturn(Optional.of(goal));
		PlanDay tuesday = tuesday();
		// (2.8 - 1) x 80 / 60 = 2.4 for each one, and 332 for running
		tuesday.setExercises(List.of(STROLL, STROLL, RUN));
		when(repository.findByUserId(USER_ID)).thenReturn(List.of(tuesday));

		PlanResponse plan = service.get();

		assertThat(plan).extracting(PlanResponse::targetKcal, PlanResponse::kilos, PlanResponse::weightDate,
				PlanResponse::outsideStudyAge)
				.containsExactly(1950, new BigDecimal("80.00"), LocalDate.of(2026, 1, 5), false);
		PlanDayResponse day = plan.days().get(1);
		assertThat(day.exercises()).extracting(PlanDayResponse.DayExercise::kcal).containsExactly(2, 2, 332);
		// 336.8, rounded at the end. The food doesn't change.
		assertThat(day.exerciseKcal()).isEqualTo(337);
		assertThat(day.total().kcal()).isEqualByComparingTo("420");
		assertThat(plan.days().get(0).exerciseKcal()).isZero();
	}

	@Test
	void withoutAWeightTheExercisesHaveNoCalories() {
		PlanDay tuesday = tuesday();
		tuesday.setExercises(List.of(RUN));
		when(repository.findByUserId(USER_ID)).thenReturn(List.of(tuesday));

		PlanResponse plan = service.get();

		assertThat(plan).extracting(PlanResponse::targetKcal, PlanResponse::kilos, PlanResponse::weightDate)
				.containsOnlyNulls();
		assertThat(plan.days().get(1).exercises())
				.containsExactly(new PlanDayResponse.DayExercise(Exercise.RUNNING, "KMH_10", 30, null));
		assertThat(plan.days().get(1).exerciseKcal()).isNull();
	}

	@Test
	void theExercisesAreSavedInOrderAndCanBeRepeated() {
		weighs("80.00");
		PlanDay tuesday = found(tuesday());
		PlanExerciseRequest run = new PlanExerciseRequest(Exercise.RUNNING, "KMH_10", 30);
		PlanExerciseRequest stroll = new PlanExerciseRequest(Exercise.WALKING, "SLOW", 1);

		PlanDayResponse day = service.save(DayOfWeek.TUESDAY,
				new PlanDayRequest(List.of(), List.of(run, stroll, run), 3L));

		assertThat(tuesday.getExercises()).containsExactly(RUN, STROLL, RUN);
		assertThat(day.exerciseKcal()).isEqualTo(666);
		assertThatThrownBy(() -> service.save(DayOfWeek.TUESDAY,
				new PlanDayRequest(List.of(), List.of(new PlanExerciseRequest(Exercise.WALKING, "KMH_10", 30)), 3L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("exercise.levelUnknown", Map.of("exercise", Exercise.WALKING));
	}

	@Test
	void aCopyReplacesTheOtherDays() {
		PlanDay tuesday = found(tuesday());
		tuesday.setExercises(List.of(RUN));
		// The amount it had before the portion changed.
		PlanItem slice = new PlanItem(breakfast,
				new FoodAmount(bread, new BigDecimal("25"), new IngredientPortion("1 slice", BigDecimal.ONE)), null, null);
		tuesday.getItems().add(slice);
		PlanDay friday = found(day(DayOfWeek.FRIDAY, new PlanItem(lunch, null, soup, BigDecimal.ONE)));
		friday.getExercises().add(STROLL);

		service.copy(DayOfWeek.TUESDAY, Set.of(DayOfWeek.FRIDAY, DayOfWeek.MONDAY));

		// In the order of the week. Monday was never saved.
		verify(repository, times(2)).saveAndFlush(saved.capture());
		assertThat(saved.getAllValues()).extracting(PlanDay::getDay).containsExactly(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
		assertThat(saved.getAllValues()).allSatisfy(day -> {
			assertThat(day.getUserId()).isEqualTo(USER_ID);
			assertThat(day.getItems()).isEqualTo(tuesday.getItems()).contains(slice);
			assertThat(day.getExercises()).containsExactly(RUN);
		});
	}

	@Test
	void copyingADayNeverSavedEmptiesTheOther() {
		PlanDay tuesday = found(tuesday());
		tuesday.getExercises().add(RUN);

		service.copy(DayOfWeek.MONDAY, Set.of(DayOfWeek.TUESDAY));

		assertThat(tuesday.getItems()).isEmpty();
		assertThat(tuesday.getExercises()).isEmpty();
	}

	@Test
	void whatIsHiddenIsOnlyCopiedToADayThatHasIt() {
		found(tuesday());
		found(day(DayOfWeek.FRIDAY, tuesday().getItems().toArray(PlanItem[]::new)));
		found(day(DayOfWeek.SATURDAY, tuesday().getItems().get(0)));

		bread.setActive(false);
		assertCopyRejected("plan.foodHidden", Map.of("foodId", 5L, "foodName", "Bread"), DayOfWeek.MONDAY);
		toast.setActive(false);
		assertCopyRejected("plan.recipeHidden", Map.of("recipeId", 7L, "recipeName", "Toast"), DayOfWeek.SATURDAY);
		verify(repository, never()).saveAndFlush(any());

		service.copy(DayOfWeek.TUESDAY, Set.of(DayOfWeek.FRIDAY));
		verify(repository).saveAndFlush(any());
	}

	@Test
	void aDayCanNotBeCopiedToItself() {
		assertCopyRejected("plan.sameDay", Map.of("day", DayOfWeek.TUESDAY), DayOfWeek.MONDAY, DayOfWeek.TUESDAY);
	}

	/** From Tuesday. */
	private void assertCopyRejected(String code, Map<String, Object> args, DayOfWeek... targets) {
		assertThatThrownBy(() -> service.copy(DayOfWeek.TUESDAY, Set.of(targets)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args").containsExactly(code, args);
	}

	private void weighs(String kilos) {
		Weight weight = new Weight();
		weight.setKilos(new BigDecimal(kilos));
		weight.setDate(LocalDate.of(2026, 1, 5));
		when(weightRepository.findFirstByUserIdOrderByDateDesc(USER_ID)).thenReturn(Optional.of(weight));
	}

	private static PlanDay day(DayOfWeek name, PlanItem... items) {
		PlanDay day = new PlanDay();
		day.setId(2L);
		day.setUserId(USER_ID);
		day.setDay(name);
		day.setItems(new ArrayList<>(List.of(items)));
		return day;
	}

	private void assertConflict(DayOfWeek day, Long version) {
		assertThatThrownBy(() -> service.save(day, new PlanDayRequest(List.of(), List.of(), version)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(repository, never()).saveAndFlush(any());
	}

	/** In a day that has nothing hidden: Wednesday was never saved. */
	private void assertRejected(String code, Map<String, Object> args, PlanMealRequest... meals) {
		assertThatThrownBy(() -> service.save(DayOfWeek.WEDNESDAY, new PlanDayRequest(List.of(meals), List.of(), null)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args").containsExactly(code, args);
		verify(repository, never()).saveAndFlush(argThat(day -> day.getDay() == DayOfWeek.WEDNESDAY));
	}

	private PlanDay found(PlanDay day) {
		lenient().when(repository.findByUserIdAndDay(USER_ID, day.getDay())).thenReturn(Optional.of(day));
		return day;
	}

	/** 30 g of bread for breakfast, and 1.5 servings of toast for lunch. */
	private PlanDay tuesday() {
		PlanDay day = new PlanDay();
		day.setId(1L);
		day.setDay(DayOfWeek.TUESDAY);
		day.setVersion(3);
		day.setItems(new ArrayList<>(List.of(
				new PlanItem(breakfast, new FoodAmount(bread, new BigDecimal("30"), null), null, null),
				new PlanItem(lunch, null, toast, new BigDecimal("1.5")))));
		return day;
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

	private Recipe recipe(Long id, String name) {
		Recipe recipe = new Recipe();
		recipe.setId(id);
		recipe.setName(name);
		recipe.setServings(2);
		recipe.setIngredients(List.of(new FoodAmount(bread, new BigDecimal("100"), null)));
		return recipe;
	}

	private static PlanMealRequest meal(Long id, PlanItemRequest... items) {
		return new PlanMealRequest(id, List.of(items));
	}

	private static PlanItemRequest amount(Long foodId, String amount) {
		return new PlanItemRequest(foodId, new BigDecimal(amount), null, null, null);
	}

	private static PlanItemRequest portion(Long foodId, String name, String quantity) {
		return new PlanItemRequest(foodId, null, new IngredientPortion(name, new BigDecimal(quantity)), null, null);
	}

	private static PlanItemRequest servings(Long recipeId, String servings) {
		return new PlanItemRequest(null, null, null, recipeId, new BigDecimal(servings));
	}
}
