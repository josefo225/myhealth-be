package com.shk.myhealth.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import com.shk.myhealth.client.usda.UsdaClient;
import com.shk.myhealth.client.usda.UsdaFood;
import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.dto.response.UsdaFoodResponse;
import com.shk.myhealth.dto.response.UsdaFoodResponse.SavedFood;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.repository.FoodRepository;

/**
 * The search in the USDA, and saving its foods in the user's list. Not transactional: a database
 * connection must not wait for another service.
 */
@Service
public class UsdaFoodService {

	private final UsdaClient usdaClient;
	private final FoodService foodService;
	private final FoodRepository foodRepository;
	private final CurrentUser currentUser;

	public UsdaFoodService(UsdaClient usdaClient, FoodService foodService, FoodRepository foodRepository,
			CurrentUser currentUser) {
		this.usdaClient = usdaClient;
		this.foodService = foodService;
		this.foodRepository = foodRepository;
		this.currentUser = currentUser;
	}

	/** @param page from 0; sometimes with fewer foods, because the ones without all the values are left out */
	public Page<UsdaFoodResponse> search(String query, int page) {
		PageRequest pageRequest = PageRequest.of(page, UsdaClient.PAGE_SIZE);
		// The USDA reads quotes, brackets, + and - as commands.
		String words = query.replaceAll("[^\\p{L}\\p{N}%]+", " ").strip();
		if (words.length() < 2) {
			return Page.empty(pageRequest);
		}
		UsdaClient.SearchPage result = usdaClient.search(words, page);
		List<Long> fdcIds = result.foods().stream().map(UsdaFood::fdcId).toList();
		Map<Long, Food> saved = foodRepository.findByUserIdAndFdcIdIn(currentUser.id(), fdcIds).stream()
				.collect(Collectors.toMap(Food::getFdcId, Function.identity()));
		return new PageImpl<>(result.foods().stream().map(food -> toResponse(food, saved.get(food.fdcId()))).toList(),
				pageRequest, result.total());
	}

	/** @param name {@code null} = the USDA's name */
	public FoodResponse save(Long fdcId, String name) {
		foodService.checkNotSaved(fdcId);
		UsdaFood food = usdaClient.find(fdcId).orElseThrow(() -> new ResourceNotFoundException("Usda", fdcId));
		return foodService.createFromUsda(food, name);
	}

	private static UsdaFoodResponse toResponse(UsdaFood food, Food saved) {
		return new UsdaFoodResponse(food.fdcId(), food.name(), food.collection(), food.per100(),
				saved == null ? null : new SavedFood(saved.getId(), saved.isActive()));
	}
}
