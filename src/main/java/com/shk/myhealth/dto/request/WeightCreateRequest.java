package com.shk.myhealth.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.shk.myhealth.config.Limits;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Body of {@code POST /api/v1/weights}. */
public record WeightCreateRequest(
		@NotNull LocalDate date,
		@NotNull @DecimalMin(Limits.MIN_KILOS) @DecimalMax(Limits.MAX_KILOS)
		@Digits(integer = 3, fraction = 2) BigDecimal kilos,
		@Valid BodyCompositionRequest composition) {
}
