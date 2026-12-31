package com.shk.myhealth.dto.request;

import jakarta.validation.constraints.NotNull;

/** Body of {@code PATCH /api/v1/foods/{id}/active}: hides the food or shows it again. */
public record FoodActiveRequest(@NotNull Boolean active, @NotNull Long version) {
}
