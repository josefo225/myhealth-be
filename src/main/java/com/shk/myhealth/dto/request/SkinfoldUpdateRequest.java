package com.shk.myhealth.dto.request;

import java.time.LocalDate;

import com.shk.myhealth.entity.Folds;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Body of {@code PUT /api/v1/skinfolds/{id}} with the version that was read. It changes everything. */
public record SkinfoldUpdateRequest(
		@NotNull LocalDate date,
		@NotNull @Valid Folds folds,
		@NotNull Long version) {
}
