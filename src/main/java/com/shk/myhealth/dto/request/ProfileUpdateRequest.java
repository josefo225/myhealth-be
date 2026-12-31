package com.shk.myhealth.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Machine;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.SkinfoldMethod;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Body of {@code PUT /api/v1/profile} with the version that was read. */
public record ProfileUpdateRequest(
		@NotNull @DecimalMin(Limits.MIN_HEIGHT_CM) @DecimalMax(Limits.MAX_HEIGHT_CM)
		@Digits(integer = 3, fraction = 1) BigDecimal heightCm,
		@NotNull LocalDate birthDate,
		@NotNull Sex sex,
		@NotNull ActivityLevel activityLevel,
		@NotNull Set<Machine> machines,
		@NotNull Set<SkinfoldMethod> skinfoldMethods,
		@NotNull Boolean tapeMeasures,
		@NotNull Long version) {
}
