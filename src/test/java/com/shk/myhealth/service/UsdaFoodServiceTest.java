package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;

import com.shk.myhealth.client.usda.UsdaClient;
import com.shk.myhealth.client.usda.UsdaFood;
import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.dto.response.UsdaFoodResponse;
import com.shk.myhealth.dto.response.UsdaFoodResponse.SavedFood;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.repository.FoodRepository;

@ExtendWith(MockitoExtension.class)
class UsdaFoodServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final Nutrients PER_100 = new Nutrients(BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE);

	@Mock
	private UsdaClient usdaClient;
	@Mock
	private FoodService foodService;
	@Mock
	private FoodRepository repository;
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private UsdaFoodService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
	}

	@Test
	void searchMarksTheFoodsTheUserHasAlsoHidden() {
		Food hidden = new Food();
		hidden.setId(3L);
		hidden.setFdcId(8L);
		hidden.setActive(false);
		when(usdaClient.search("banana", 1)).thenReturn(new UsdaClient.SearchPage(List.of(food(7L), food(8L)), 45));
		when(repository.findByUserIdAndFdcIdIn(USER_ID, List.of(7L, 8L))).thenReturn(List.of(hidden));

		Page<UsdaFoodResponse> page = service.search("banana", 1);

		assertThat(page.getTotalElements()).isEqualTo(45);
		assertThat(page.getNumber()).isEqualTo(1);
		assertThat(page).containsExactly(new UsdaFoodResponse(7L, "Banana", "Foundation", PER_100, null),
				new UsdaFoodResponse(8L, "Banana", "Foundation", PER_100, new SavedFood(3L, false)));
	}

	@Test
	void searchSendsOnlyWords() {
		when(usdaClient.search(any(), anyInt()))
				.thenReturn(new UsdaClient.SearchPage(List.of(), 0));

		service.search(" +2% \"milk\" (jalapeño)* ", 0);

		verify(usdaClient).search("2% milk jalapeño", 0);
	}

	@Test
	void searchWithLessThanTwoLettersIsEmpty() {
		assertThat(service.search("(*)", 0)).isEmpty();
		assertThat(service.search(" a ", 0)).isEmpty();
		verifyNoInteractions(usdaClient);
	}

	@Test
	void saveReadsTheFoodFromTheUsda() {
		UsdaFood food = food(7L);
		FoodResponse saved = new FoodResponse(1L, "Plátano", null, null, null, null, List.of(), null, true, 0);
		when(usdaClient.find(7L)).thenReturn(Optional.of(food));
		when(foodService.createFromUsda(food, "Plátano")).thenReturn(saved);

		assertThat(service.save(7L, "Plátano")).isEqualTo(saved);
	}

	@Test
	void aSavedFoodIsRejectedWithoutAskingTheUsda() {
		doThrow(new BusinessRuleException("food.usdaTaken", "", Map.of())).when(foodService).checkNotSaved(7L);

		assertThatThrownBy(() -> service.save(7L, null)).isInstanceOf(BusinessRuleException.class);
		verify(usdaClient, never()).find(anyLong());
	}

	@Test
	void aFoodTheUsdaDoesNotHaveIsNotFound() {
		when(usdaClient.find(7L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.save(7L, null)).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code", "args").containsExactly("usda.notFound", Map.of("id", 7L));
	}

	private static UsdaFood food(Long fdcId) {
		return new UsdaFood(fdcId, "Banana", "Foundation", PER_100, List.of());
	}
}
