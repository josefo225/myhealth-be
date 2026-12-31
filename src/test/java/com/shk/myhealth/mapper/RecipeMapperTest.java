package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.request.IngredientRequest;
import com.shk.myhealth.dto.request.RecipeCreateRequest;
import com.shk.myhealth.dto.request.RecipeUpdateRequest;
import com.shk.myhealth.dto.response.RecipeResponse;
import com.shk.myhealth.dto.response.RecipeSummaryResponse;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.IngredientPortion;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Recipe;
import com.shk.myhealth.entity.RecipeIngredient;

class RecipeMapperTest {

	private static final Nutrients ONE = nutrients(1);
	private static final Nutrients TWO = nutrients(2);
	private static final List<IngredientRequest> REQUESTED = List.of(new IngredientRequest(5L, BigDecimal.TEN, null));

	private final RecipeMapper mapper = Mappers.getMapper(RecipeMapper.class);

	@Test
	void createRequestToEntityWithoutTheIngredients() {
		Recipe recipe = mapper.toEntity(new RecipeCreateRequest(" Toast ", 2, REQUESTED));

		assertThat(recipe.getUserId()).isNull();
		assertThat(recipe.getIngredients()).isEmpty();
		assertThat(mapper.toSummary(recipe, ONE)).isEqualTo(new RecipeSummaryResponse(null, "Toast", 2, ONE, true, 0));
	}

	@Test
	void updateNeverCopiesTheManagedFields() {
		UUID userId = UUID.randomUUID();
		Recipe recipe = new Recipe();
		recipe.setId(1L);
		recipe.setUserId(userId);
		recipe.setActive(false);
		recipe.setVersion(3);

		mapper.update(new RecipeUpdateRequest("Toast", 4, REQUESTED, 9L), recipe);

		assertThat(recipe.getUserId()).isEqualTo(userId);
		assertThat(recipe.getIngredients()).isEmpty();
		assertThat(mapper.toResponse(recipe, List.of(), ONE, TWO))
				.isEqualTo(new RecipeResponse(1L, "Toast", 4, List.of(), ONE, TWO, false, 3));
	}

	@Test
	void anIngredientHasItsFood() {
		Food food = new Food();
		food.setId(5L);
		food.setName("Milk");
		food.setUnit(FoodUnit.ML);
		food.setActive(false);
		IngredientPortion portion = new IngredientPortion("1 cup", BigDecimal.TWO);

		assertThat(mapper.toResponse(new RecipeIngredient(food, new BigDecimal("480.0000"), portion), new BigDecimal("480.00"),
				ONE)).isEqualTo(new RecipeResponse.Ingredient(new RecipeResponse.IngredientFood(5L, "Milk", FoodUnit.ML, false),
						new BigDecimal("480.00"), portion, ONE));
	}

	private static Nutrients nutrients(int value) {
		BigDecimal number = BigDecimal.valueOf(value);
		return new Nutrients(number, number, number, number);
	}
}
