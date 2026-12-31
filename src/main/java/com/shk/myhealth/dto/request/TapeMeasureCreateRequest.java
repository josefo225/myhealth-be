package com.shk.myhealth.dto.request;

import java.time.LocalDate;

import com.shk.myhealth.entity.Measures;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Body of {@code POST /api/v1/tape-measures}. */
public record TapeMeasureCreateRequest(
		@NotNull LocalDate date,
		@NotNull @Valid Measures measures) {
}
