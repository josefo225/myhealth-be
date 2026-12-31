package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Machine;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.SkinfoldMethod;

/** The current user's profile. It has no id: each user has only one. */
public record ProfileResponse(
		BigDecimal heightCm,
		LocalDate birthDate,
		Sex sex,
		ActivityLevel activityLevel,
		Set<Machine> machines,
		Set<SkinfoldMethod> skinfoldMethods,
		boolean tapeMeasures,
		long version) {
}
