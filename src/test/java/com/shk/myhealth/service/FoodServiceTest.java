package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.client.usda.UsdaFood;
import com.shk.myhealth.config.CurrentUser;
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

@ExtendWith(MockitoExtension.class)
class FoodServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final Pageable PAGE = PageRequest.of(0, 20);
	private static final BigDecimal THIRTY = new BigDecimal("30");
	private static final Nutrients LABEL = nutrients("120", "3", "20.5", "2.5");
	private static final List<Portion> PORTIONS = List.of(new Portion("1 slice", THIRTY));

	@Mock
	private FoodRepository repository;
	@Mock
	private RecipeRepository recipeRepository;
	@Mock
	private PlanDayRepository planDayRepository;
	@Mock
	private DayItemRepository dayItemRepository;
	@Spy
	private FoodMapper mapper = Mappers.getMapper(FoodMapper.class);
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private FoodService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
		lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void aBlankNameIsNotAFilter() {
		when(repository.search(USER_ID, true, null, PAGE)).thenReturn(new PageImpl<>(List.of(own())));
		when(repository.search(USER_ID, false, "bread", PAGE)).thenReturn(Page.empty());

		assertThat(service.list(true, " ", PAGE)).extracting(FoodResponse::name).containsExactly("Bread");
		assertThat(service.list(false, " bread ", PAGE)).isEmpty();
	}

	@Test
	void theLabelStaysAsTypedAndThe100AreCalculated() {
		FoodResponse food = service.create(create(FoodUnit.G, "30", LABEL));

		assertThat(food.amount()).isEqualTo(THIRTY);
		assertThat(food.nutrients()).isEqualTo(LABEL);
		// 20.5 / 30 x 100 = 68.33; 2.5 / 30 x 100 = 8.33
		assertThat(food.per100()).isEqualTo(nutrients("400.0", "10.0", "68.3", "8.3"));
		assertThat(food.portions()).isEqualTo(PORTIONS);
		assertThat(food.usda()).isNull();
		assertThat(food.active()).isTrue();
		verify(repository).save(argThat(saved -> saved.getUserId() == USER_ID));
	}

	@Test
	void theCaloriesHaveALimitFor100() {
		// For 30: 300 kcal are exactly 1,000 for 100.
		service.create(create(FoodUnit.G, "30", nutrients("300", "0", "0", "0")));

		assertThatThrownBy(() -> service.create(create(FoodUnit.ML, "30", nutrients("300.01", "0", "0", "0"))))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("food.kcalTooHigh", Map.of("max", 1000, "unit", FoodUnit.ML));
	}

	@Test
	void theNutrientsHaveALimitForEachUnit() {
		service.create(create(FoodUnit.G, "10", nutrients("0", "1", "4", "6")));
		assertThatThrownBy(() -> service.create(create(FoodUnit.G, "10", nutrients("0", "1", "4", "6.01"))))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("food.nutrientsTooHigh", Map.of("max", 110, "unit", FoodUnit.G));

		service.create(create(FoodUnit.ML, "10", nutrients("0", "0", "16", "0")));
		assertThatThrownBy(() -> service.create(create(FoodUnit.ML, "10", nutrients("0", "0", "16.01", "0"))))
				.isInstanceOf(BusinessRuleException.class).extracting("args")
				.isEqualTo(Map.of("max", 160, "unit", FoodUnit.ML));
	}

	@Test
	void theErrorOfARepeatedNameSaysWhichFoodHasIt() {
		Food hidden = own();
		hidden.setActive(false);
		when(repository.findSameName(USER_ID, "Bread")).thenReturn(List.of(hidden));

		assertThatThrownBy(() -> service.create(create(FoodUnit.G, "30", LABEL)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("food.nameTaken", Map.of("id", 1L, "name", "Bread", "active", false));
		verify(repository, never()).save(any());
	}

	@Test
	void twoPortionsWithTheSameNameAreRejected() {
		List<Portion> repeated = List.of(new Portion("1 cup", THIRTY), new Portion(" 1 CUP ", BigDecimal.TEN));

		assertThatThrownBy(() -> service.create(new FoodCreateRequest("Bread", FoodUnit.G, THIRTY, LABEL, repeated)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("food.portionRepeated", Map.of("name", "1 CUP"));
	}

	@Test
	void updateChangesAnOwnFoodAndCanKeepItsName() {
		Food food = found(own());
		when(repository.findSameName(USER_ID, "Bread")).thenReturn(List.of(food));

		FoodResponse response = service.update(1L,
				new FoodUpdateRequest("Bread", FoodUnit.ML, BigDecimal.TEN, nutrients("10", "0", "1", "0"), List.of(), 2L));

		assertThat(response.unit()).isEqualTo(FoodUnit.ML);
		assertThat(response.per100().kcal()).isEqualByComparingTo("100");
		assertThat(response.portions()).isEmpty();
		verify(repository).saveAndFlush(food);
	}

	@Test
	void updateChecksTheSameRules() {
		found(own());

		assertThatThrownBy(() -> service.update(1L,
				new FoodUpdateRequest("Bread", FoodUnit.G, THIRTY, nutrients("301", "0", "0", "0"), List.of(), 2L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("food.kcalTooHigh");
		Food other = own();
		other.setId(9L);
		when(repository.findSameName(USER_ID, "Toast")).thenReturn(List.of(other));
		assertThatThrownBy(() -> service.update(1L, update("Toast", LABEL)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("food.nameTaken");
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void theUnitOfAFoodInARecipeCanNotChange() {
		found(own());
		when(recipeRepository.existsByUserIdAndIngredientsFoodId(USER_ID, 1L)).thenReturn(true);

		assertThatThrownBy(() -> service.update(1L, new FoodUpdateRequest("Bread", FoodUnit.ML, THIRTY, LABEL, PORTIONS, 2L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("food.unitInUse", Map.of("unit", FoodUnit.G));
		verify(repository, never()).saveAndFlush(any());
		assertThat(service.update(1L, update("White bread", LABEL)).name()).isEqualTo("White bread");
	}

	@Test
	void theUnitOfAFoodInTheWeeklyPlanOrInADayCanNotChange() {
		found(own());
		when(planDayRepository.existsByUserIdAndItemsFoodAmountFoodId(USER_ID, 1L)).thenReturn(true, false);
		when(dayItemRepository.existsByDayUserIdAndFoodId(USER_ID, 1L)).thenReturn(true, false);
		FoodUpdateRequest request = new FoodUpdateRequest("Bread", FoodUnit.ML, THIRTY, LABEL, PORTIONS, 2L);

		// The plan has it, and then only some day.
		for (int i = 0; i < 2; i++) {
			assertThatThrownBy(() -> service.update(1L, request)).isInstanceOf(BusinessRuleException.class)
					.extracting("code", "args").containsExactly("food.unitInUse", Map.of("unit", FoodUnit.G));
		}
		verify(repository, never()).saveAndFlush(any());
		assertThat(service.update(1L, request).unit()).isEqualTo(FoodUnit.ML);
	}

	@Test
	void inAUsdaFoodOnlyTheNameAndThePortionsChange() {
		Food food = found(usda());

		// The same numbers with other decimals are the same values.
		FoodResponse response = service.update(1L, new FoodUpdateRequest("Plátano", FoodUnit.G, new BigDecimal("100"),
				nutrients("97.0", "0.74", "22.71", "0.28"), PORTIONS, 2L));
		assertThat(response.name()).isEqualTo("Plátano");
		assertThat(response.usda()).isEqualTo(new FoodResponse.UsdaSource(7L, "Banana, raw"));
		assertThat(food.getPortions()).isEqualTo(PORTIONS);

		for (FoodUpdateRequest changed : List.of(
				new FoodUpdateRequest("A", FoodUnit.ML, new BigDecimal("100"), food.getNutrients(), PORTIONS, 2L),
				new FoodUpdateRequest("A", FoodUnit.G, THIRTY, food.getNutrients(), PORTIONS, 2L),
				usdaUpdate("98", "0.74", "22.71", "0.28"), usdaUpdate("97", "0.75", "22.71", "0.28"),
				usdaUpdate("97", "0.74", "22.72", "0.28"), usdaUpdate("97", "0.74", "22.71", "0.29"))) {
			assertThatThrownBy(() -> service.update(1L, changed)).isInstanceOf(BusinessRuleException.class)
					.extracting("code").isEqualTo("food.usdaValues");
		}
	}

	@Test
	void aUsdaFoodIsSavedFor100Grams() {
		String longName = "x".repeat(600);
		FoodResponse food = service.createFromUsda(usdaFood("Banana, raw"), "Plátano");

		assertThat(food.name()).isEqualTo("Plátano");
		assertThat(food.unit()).isEqualTo(FoodUnit.G);
		assertThat(food.amount()).isEqualByComparingTo("100");
		assertThat(food.per100().carbsGrams()).isEqualByComparingTo("22.7");
		assertThat(food.portions()).isEqualTo(PORTIONS);
		assertThat(food.usda()).isEqualTo(new FoodResponse.UsdaSource(7L, "Banana, raw"));
		assertThat(service.createFromUsda(usdaFood("Banana, raw"), null).name()).isEqualTo("Banana, raw");
		assertThat(service.createFromUsda(usdaFood(longName), null))
				.satisfies(cut -> assertThat(cut.name()).hasSize(200))
				.satisfies(cut -> assertThat(cut.usda().name()).hasSize(500));
	}

	@Test
	void aUsdaFoodIsSavedOnlyOnce() {
		when(repository.findByUserIdAndFdcId(USER_ID, 7L)).thenReturn(Optional.of(usda()));

		assertThatThrownBy(() -> service.createFromUsda(usdaFood("Banana, raw"), "Other"))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("food.usdaTaken", Map.of("id", 1L, "name", "Banana, raw", "active", true));
		verify(repository, never()).save(any());
	}

	@Test
	void changeActiveHidesTheFoodAndShowsItAgain() {
		found(own());

		assertThat(service.changeActive(1L, new FoodActiveRequest(false, 2L)).active()).isFalse();
		assertThat(service.changeActive(1L, new FoodActiveRequest(true, 2L)).active()).isTrue();
	}

	@Test
	void anOldVersionIsAConflict() {
		found(own());

		assertThatThrownBy(() -> service.update(1L, new FoodUpdateRequest("A", FoodUnit.G, THIRTY, LABEL, PORTIONS, 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		assertThatThrownBy(() -> service.changeActive(1L, new FoodActiveRequest(false, 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void anUnknownOrAnotherUsersFoodIsNotFound() {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(1L)).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code").isEqualTo("food.notFound");
		assertThatThrownBy(() -> service.update(1L, update("A", LABEL))).isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.changeActive(1L, new FoodActiveRequest(false, 2L)))
				.isInstanceOf(ResourceNotFoundException.class);
	}

	private Food found(Food food) {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.of(food));
		return food;
	}

	private static Food own() {
		Food food = new Food();
		food.setId(1L);
		food.setName("Bread");
		food.setUnit(FoodUnit.G);
		food.setAmount(THIRTY);
		food.setNutrients(LABEL);
		food.setPortions(new ArrayList<>(PORTIONS));
		food.setVersion(2);
		return food;
	}

	private static Food usda() {
		Food food = own();
		food.setName("Banana, raw");
		food.setAmount(new BigDecimal("100.00"));
		food.setNutrients(nutrients("97.00", "0.74", "22.71", "0.28"));
		food.setFdcId(7L);
		food.setUsdaName("Banana, raw");
		return food;
	}

	private static UsdaFood usdaFood(String name) {
		return new UsdaFood(7L, name, "Foundation", nutrients("97", "0.74", "22.71", "0.28"), PORTIONS);
	}

	private static FoodCreateRequest create(FoodUnit unit, String amount, Nutrients nutrients) {
		return new FoodCreateRequest("Bread", unit, new BigDecimal(amount), nutrients, PORTIONS);
	}

	private static FoodUpdateRequest update(String name, Nutrients nutrients) {
		return new FoodUpdateRequest(name, FoodUnit.G, THIRTY, nutrients, PORTIONS, 2L);
	}

	private static FoodUpdateRequest usdaUpdate(String kcal, String protein, String carbs, String fat) {
		return new FoodUpdateRequest("A", FoodUnit.G, new BigDecimal("100"), nutrients(kcal, protein, carbs, fat), PORTIONS,
				2L);
	}

	private static Nutrients nutrients(String kcal, String protein, String carbs, String fat) {
		return new Nutrients(new BigDecimal(kcal), new BigDecimal(protein), new BigDecimal(carbs), new BigDecimal(fat));
	}
}
