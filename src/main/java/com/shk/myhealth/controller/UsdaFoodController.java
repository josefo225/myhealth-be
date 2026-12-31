package com.shk.myhealth.controller;

import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.UsdaFoodSaveRequest;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.dto.response.UsdaFoodResponse;
import com.shk.myhealth.service.UsdaFoodService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** The foods of the USDA's FoodData Central: search them, and save one in the user's foods. */
@RestController
@RequestMapping("/api/v1/usda-foods")
public class UsdaFoodController {

	private final UsdaFoodService usdaFoodService;

	public UsdaFoodController(UsdaFoodService usdaFoodService) {
		this.usdaFoodService = usdaFoodService;
	}

	@GetMapping
	PagedModel<UsdaFoodResponse> search(@RequestParam @Size(min = 2, max = 100) String query,
			@RequestParam(defaultValue = "0") @Min(0) @Max(400) int page) {
		return new PagedModel<>(usdaFoodService.search(query, page));
	}

	@PostMapping("/{fdcId}/save")
	@ResponseStatus(HttpStatus.CREATED)
	FoodResponse save(@PathVariable Long fdcId, @Valid @RequestBody UsdaFoodSaveRequest request) {
		return usdaFoodService.save(fdcId, request.name());
	}
}
