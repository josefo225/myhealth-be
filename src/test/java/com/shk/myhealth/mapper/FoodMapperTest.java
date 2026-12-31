package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.request.FoodCreateRequest;
import com.shk.myhealth.dto.request.FoodUpdateRequest;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;

class FoodMapperTest {

	private static final Nutrients LABEL = nutrients(1);
	private static final Nutrients PER_100 = nutrients(5);
	private static final List<Portion> PORTIONS = List.of(new Portion("1 slice", BigDecimal.TEN));

	private final FoodMapper mapper = Mappers.getMapper(FoodMapper.class);

	@Test
	void createRequestToEntity() {
		Food food = mapper.toEntity(new FoodCreateRequest(" Bread ", FoodUnit.ML, BigDecimal.TEN, LABEL, PORTIONS));

		assertThat(food.getId()).isNull();
		assertThat(food.getUserId()).isNull();
		assertThat(food.getFdcId()).isNull();
		assertThat(food.isActive()).isTrue();
		assertThat(mapper.toResponse(food, PER_100, null)).isEqualTo(
				new FoodResponse(null, "Bread", FoodUnit.ML, BigDecimal.TEN, LABEL, PER_100, PORTIONS, null, true, 0));
	}

	@Test
	void updateNeverCopiesTheManagedFields() {
		UUID userId = UUID.randomUUID();
		Food food = new Food();
		food.setId(1L);
		food.setUserId(userId);
		food.setFdcId(7L);
		food.setUsdaName("Banana, raw");
		food.setActive(false);
		food.setVersion(3);
		food.setPortions(new ArrayList<>(List.of(new Portion("Old", BigDecimal.ONE))));

		mapper.update(new FoodUpdateRequest("Banana", FoodUnit.G, BigDecimal.TEN, LABEL, PORTIONS, 9L), food);

		assertThat(food.getUserId()).isEqualTo(userId);
		assertThat(food.getFdcId()).isEqualTo(7L);
		assertThat(food.getUsdaName()).isEqualTo("Banana, raw");
		FoodResponse.UsdaSource source = new FoodResponse.UsdaSource(7L, "Banana, raw");
		assertThat(mapper.toResponse(food, PER_100, source)).isEqualTo(
				new FoodResponse(1L, "Banana", FoodUnit.G, BigDecimal.TEN, LABEL, PER_100, PORTIONS, source, false, 3));
	}

	private static Nutrients nutrients(int first) {
		return new Nutrients(BigDecimal.valueOf(first), BigDecimal.valueOf(first + 1), BigDecimal.valueOf(first + 2),
				BigDecimal.valueOf(first + 3));
	}
}
