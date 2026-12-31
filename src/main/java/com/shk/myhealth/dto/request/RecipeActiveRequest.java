package com.shk.myhealth.dto.request;

import jakarta.validation.constraints.NotNull;

/** Body of {@code PATCH /api/v1/recipes/{id}/active}: hides the recipe or shows it again. */
public record RecipeActiveRequest(@NotNull Boolean active, @NotNull Long version) {
}
