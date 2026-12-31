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

import com.shk.myhealth.dto.request.RecipeActiveRequest;
import com.shk.myhealth.dto.request.RecipeCreateRequest;
import com.shk.myhealth.dto.request.RecipeUpdateRequest;
import com.shk.myhealth.dto.response.RecipeResponse;
import com.shk.myhealth.dto.response.RecipeSummaryResponse;
import com.shk.myhealth.service.RecipeService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/recipes")
public class RecipeController {

	private final RecipeService recipeService;

	public RecipeController(RecipeService recipeService) {
		this.recipeService = recipeService;
	}

	@GetMapping
	PagedModel<RecipeSummaryResponse> list(@RequestParam(defaultValue = "true") boolean active,
			@RequestParam(required = false) String name, @SortDefault(sort = "name") Pageable pageable) {
		return new PagedModel<>(recipeService.list(active, name, pageable));
	}

	@GetMapping("/{id}")
	RecipeResponse get(@PathVariable Long id) {
		return recipeService.get(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	RecipeResponse create(@Valid @RequestBody RecipeCreateRequest request) {
		return recipeService.create(request);
	}

	@PutMapping("/{id}")
	RecipeResponse update(@PathVariable Long id, @Valid @RequestBody RecipeUpdateRequest request) {
		return recipeService.update(id, request);
	}

	@PatchMapping("/{id}/active")
	RecipeResponse changeActive(@PathVariable Long id, @Valid @RequestBody RecipeActiveRequest request) {
		return recipeService.changeActive(id, request);
	}
}
