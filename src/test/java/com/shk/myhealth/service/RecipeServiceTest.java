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
import java.util.Set;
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

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.dto.request.RecipeActiveRequest;
import com.shk.myhealth.dto.request.RecipeCreateRequest;
import com.shk.myhealth.dto.request.RecipeUpdateRequest;
import com.shk.myhealth.dto.response.RecipeResponse;
import com.shk.myhealth.dto.response.RecipeSummaryResponse;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodUnit;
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

@ExtendWith(MockitoExtension.class)
class RecipeServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final Pageable PAGE = PageRequest.of(0, 20);

	/** For 30 g: 120 kcal, 3 g, 20.5 g and 2.5 g. Portion "1 slice" = 30.25 g. */
	private final Food bread = food(5L, "Bread", "30", nutrients("120", "3", "20.5", "2.5"));
	/** For 100 g: 700 kcal, 0 g, 0 g and 80 g. */
	private final Food butter = food(6L, "Butter", "100", nutrients("700", "0", "0", "80"));

	@Mock
	private RecipeRepository repository;
	@Mock
	private FoodRepository foodRepository;
	@Spy
	private RecipeMapper mapper = Mappers.getMapper(RecipeMapper.class);
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private RecipeService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(foodRepository.findByUserIdAndIdIn(any(), any())).thenAnswer(call -> {
			Set<Long> ids = call.getArgument(1);
			return call.getArgument(0) == USER_ID
					? List.of(bread, butter).stream().filter(food -> ids.contains(food.getId())).toList() : List.of();
		});
		lenient().when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
		lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void theListHasTheValuesOfOneServing() {
		when(repository.search(USER_ID, true, null, PAGE)).thenReturn(new PageImpl<>(List.of(toast())));
		when(repository.search(USER_ID, false, "toast", PAGE)).thenReturn(Page.empty());

		// 60 g of bread = 240 kcal, for 2 servings.
		assertThat(service.list(true, " ", PAGE)).containsExactly(
				new RecipeSummaryResponse(1L, "Toast", 2, nutrients("120.0", "3.0", "20.5", "2.5"), true, 2));
		assertThat(service.list(false, " toast ", PAGE)).isEmpty();
	}

	@Test
	void createCalculatesEverythingAndRoundsAtTheEnd() {
		RecipeResponse recipe = service.create(create(3, portion(5L, "1 SLICE", "1.5"), amount(6L, "10"), amount(5L, "1")));

		// 30.25 x 1.5 = 45.375 g. 181.5 + 70 + 4 = 255.5 kcal, and 85.1667 for each serving.
		assertThat(recipe.ingredients()).extracting(RecipeResponse.Ingredient::amount)
				.containsExactly(new BigDecimal("45.38"), new BigDecimal("10.00"), new BigDecimal("1.00"));
		assertThat(recipe.ingredients()).extracting(ingredient -> ingredient.nutrients().kcal())
				.containsExactly(new BigDecimal("181.5"), new BigDecimal("70.0"), new BigDecimal("4.0"));
		assertThat(recipe.ingredients()).extracting(ingredient -> ingredient.food().name())
				.containsExactly("Bread", "Butter", "Bread");
		assertThat(recipe.ingredients().get(0).portion())
				.isEqualTo(new IngredientPortion("1 slice", new BigDecimal("1.5")));
		assertThat(recipe.ingredients().get(1).portion()).isNull();
		assertThat(recipe.total().kcal()).isEqualTo(new BigDecimal("255.5"));
		assertThat(recipe.perServing().kcal()).isEqualTo(new BigDecimal("85.2"));
		verify(repository).save(argThat(saved -> saved.getUserId() == USER_ID
				&& saved.getIngredients().get(0).amount().compareTo(new BigDecimal("45.375")) == 0));
	}

	@Test
	void anIngredientHasAnAmountOrAPortionAndNotBoth() {
		IngredientPortion slice = new IngredientPortion("1 slice", BigDecimal.ONE);

		for (IngredientRequest wrong : List.of(new IngredientRequest(5L, null, null),
				new IngredientRequest(5L, BigDecimal.TEN, slice))) {
			assertRejected(create(1, amount(5L, "10"), wrong), "recipe.amountOrPortion", Map.of("position", 1));
		}
	}

	@Test
	void anUnknownOrAnotherUsersFoodIsRejected() {
		assertRejected(create(1, amount(9L, "10")), "food.unknown", Map.of("foodId", 9L));
	}

	@Test
	void anUnknownPortionSaysWhichFoodAndPortion() {
		assertRejected(create(1, portion(5L, "1 loaf", "1")), "recipe.portionUnknown",
				Map.of("foodId", 5L, "foodName", "Bread", "portion", "1 loaf"));
	}

	@Test
	void aRepeatedNameSaysWhichRecipeHasIt() {
		Recipe hidden = toast();
		hidden.setActive(false);
		when(repository.findSameName(USER_ID, "Toast")).thenReturn(List.of(hidden));

		assertRejected(create(1, amount(5L, "10")), "recipe.nameTaken", Map.of("id", 1L, "name", "Toast", "active", false));
	}

	@Test
	void aHiddenFoodCanStayButNotBeAdded() {
		found(toast());
		bread.setActive(false);
		butter.setActive(false);

		assertThat(service.update(1L, update(amount(5L, "20"))).ingredients().get(0).food().active()).isFalse();
		assertThatThrownBy(() -> service.update(1L, update(amount(5L, "20"), amount(6L, "20"))))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("recipe.foodHidden", Map.of("foodId", 6L, "foodName", "Butter"));
		assertRejected(create(1, amount(5L, "20")), "recipe.foodHidden", Map.of("foodId", 5L, "foodName", "Bread"));
	}

	@Test
	void aChangedPortionOnlyCountsWhenTheRecipeIsSaved() {
		Recipe toast = found(toast());
		toast.setIngredients(new ArrayList<>(List.of(new RecipeIngredient(bread, new BigDecimal("60"),
				new IngredientPortion("1 slice", BigDecimal.TWO)))));
		bread.setPortions(List.of(new Portion("1 slice", new BigDecimal("40"))));

		assertThat(service.get(1L).ingredients().get(0).amount()).isEqualByComparingTo("60");
		assertThat(service.changeActive(1L, new RecipeActiveRequest(true, 2L)).ingredients().get(0).amount())
				.isEqualByComparingTo("60");
		assertThat(service.update(1L, update(portion(5L, "1 slice", "2"))).ingredients().get(0).amount())
				.isEqualByComparingTo("80");
	}

	@Test
	void updateReplacesTheIngredientsAndCanKeepTheName() {
		Recipe toast = found(toast());
		when(repository.findSameName(USER_ID, "Toast")).thenReturn(List.of(toast));

		RecipeResponse response = service.update(1L, update(amount(6L, "10"), amount(5L, "30")));

		assertThat(response.servings()).isEqualTo(4);
		assertThat(response.ingredients()).extracting(ingredient -> ingredient.food().id()).containsExactly(6L, 5L);
		assertThat(response.total().kcal()).isEqualByComparingTo("190");
		verify(repository).saveAndFlush(toast);
	}

	@Test
	void changeActiveHidesTheRecipeAndShowsItAgain() {
		found(toast());

		assertThat(service.changeActive(1L, new RecipeActiveRequest(false, 2L)).active()).isFalse();
		assertThat(service.changeActive(1L, new RecipeActiveRequest(true, 2L)).active()).isTrue();
	}

	@Test
	void anOldVersionIsAConflict() {
		found(toast());

		assertThatThrownBy(() -> service.update(1L, new RecipeUpdateRequest("A", 1, List.of(amount(5L, "1")), 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		assertThatThrownBy(() -> service.changeActive(1L, new RecipeActiveRequest(false, 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void anUnknownOrAnotherUsersRecipeIsNotFound() {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(1L)).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code").isEqualTo("recipe.notFound");
		assertThatThrownBy(() -> service.update(1L, update(amount(5L, "1")))).isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.changeActive(1L, new RecipeActiveRequest(false, 2L)))
				.isInstanceOf(ResourceNotFoundException.class);
	}

	private void assertRejected(RecipeCreateRequest request, String code, Map<String, Object> args) {
		assertThatThrownBy(() -> service.create(request)).isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly(code, args);
		verify(repository, never()).save(any());
	}

	private Recipe found(Recipe recipe) {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.of(recipe));
		return recipe;
	}

	/** 60 g of bread for 2 servings. */
	private Recipe toast() {
		Recipe recipe = new Recipe();
		recipe.setId(1L);
		recipe.setName("Toast");
		recipe.setServings(2);
		recipe.setIngredients(new ArrayList<>(List.of(new RecipeIngredient(bread, new BigDecimal("60"), null))));
		recipe.setVersion(2);
		return recipe;
	}

	private static Food food(Long id, String name, String amount, Nutrients nutrients) {
		Food food = new Food();
		food.setId(id);
		food.setName(name);
		food.setUnit(FoodUnit.G);
		food.setAmount(new BigDecimal(amount));
		food.setNutrients(nutrients);
		food.setPortions(List.of(new Portion("1 slice", new BigDecimal("30.25"))));
		return food;
	}

	private static RecipeCreateRequest create(int servings, IngredientRequest... ingredients) {
		return new RecipeCreateRequest("Toast", servings, List.of(ingredients));
	}

	private static RecipeUpdateRequest update(IngredientRequest... ingredients) {
		return new RecipeUpdateRequest("Toast", 4, List.of(ingredients), 2L);
	}

	private static IngredientRequest amount(Long foodId, String amount) {
		return new IngredientRequest(foodId, new BigDecimal(amount), null);
	}

	private static IngredientRequest portion(Long foodId, String name, String quantity) {
		return new IngredientRequest(foodId, null, new IngredientPortion(name, new BigDecimal(quantity)));
	}

	private static Nutrients nutrients(String kcal, String protein, String carbs, String fat) {
		return new Nutrients(new BigDecimal(kcal), new BigDecimal(protein), new BigDecimal(carbs), new BigDecimal(fat));
	}
}
