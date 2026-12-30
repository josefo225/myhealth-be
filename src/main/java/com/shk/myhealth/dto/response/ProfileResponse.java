package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Sex;

/** The current user's profile. It has no id: each user has only one. */
public record ProfileResponse(
		BigDecimal heightCm,
		LocalDate birthDate,
		Sex sex,
		ActivityLevel activityLevel,
		long version) {
}
