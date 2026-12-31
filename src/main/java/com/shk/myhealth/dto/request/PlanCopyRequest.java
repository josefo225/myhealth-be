package com.shk.myhealth.dto.request;

import java.time.DayOfWeek;
import java.util.Set;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code POST /api/v1/plan/{day}/copy}.
 *
 * @param days the ones to replace
 */
public record PlanCopyRequest(@NotEmpty Set<@NotNull DayOfWeek> days) {
}
