package com.shk.myhealth.dto.request;

import java.util.List;

import com.shk.myhealth.config.Limits;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/v1/recipes}. */
public record RecipeCreateRequest(
		@NotBlank @Size(max = Limits.MAX_RECIPE_NAME) String name,
		@NotNull @Min(1) @Max(Limits.MAX_SERVINGS) Integer servings,
		@NotNull @Size(min = 1, max = Limits.MAX_INGREDIENTS) List<@NotNull @Valid IngredientRequest> ingredients) {

	public RecipeCreateRequest {
		name = name == null ? null : name.strip();
	}
}
