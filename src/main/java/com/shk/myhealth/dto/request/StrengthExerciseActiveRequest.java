package com.shk.myhealth.dto.request;

import jakarta.validation.constraints.NotNull;

/** Body of {@code PATCH /api/v1/strength-exercises/{id}/active}: hides the exercise or shows it again. */
public record StrengthExerciseActiveRequest(@NotNull Boolean active, @NotNull Long version) {
}
