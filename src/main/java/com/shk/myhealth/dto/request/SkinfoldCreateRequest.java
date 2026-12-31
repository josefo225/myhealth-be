package com.shk.myhealth.dto.request;

import java.time.LocalDate;

import com.shk.myhealth.entity.Folds;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Body of {@code POST /api/v1/skinfolds}. */
public record SkinfoldCreateRequest(
		@NotNull LocalDate date,
		@NotNull @Valid Folds folds) {
}
