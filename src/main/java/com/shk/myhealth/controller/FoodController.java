package com.shk.myhealth.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shk.myhealth.dto.request.FoodActiveRequest;
import com.shk.myhealth.dto.request.FoodCreateRequest;
import com.shk.myhealth.dto.request.FoodUpdateRequest;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.service.FoodService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/foods")
public class FoodController {

	private final FoodService foodService;

	public FoodController(FoodService foodService) {
		this.foodService = foodService;
	}

	@GetMapping
	PagedModel<FoodResponse> list(@RequestParam(defaultValue = "true") boolean active,
			@RequestParam(required = false) String name, @SortDefault(sort = "name") Pageable pageable) {
		return new PagedModel<>(foodService.list(active, name, pageable));
	}

	@GetMapping("/{id}")
	FoodResponse get(@PathVariable Long id) {
		return foodService.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	FoodResponse create(@Valid @RequestBody FoodCreateRequest request) {
		return foodService.create(request);
	}

	@PutMapping("/{id}")
	FoodResponse update(@PathVariable Long id, @Valid @RequestBody FoodUpdateRequest request) {
		return foodService.update(id, request);
	}

	@PatchMapping("/{id}/active")
	FoodResponse changeActive(@PathVariable Long id, @Valid @RequestBody FoodActiveRequest request) {
		return foodService.changeActive(id, request);
	}
}
