package com.shk.myhealth.dto.request;

import java.time.LocalDate;

import com.shk.myhealth.entity.Measures;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Body of {@code PUT /api/v1/tape-measures/{id}} with the version that was read. It changes everything. */
public record TapeMeasureUpdateRequest(
		@NotNull LocalDate date,
		@NotNull @Valid Measures measures,
		@NotNull Long version) {
}
