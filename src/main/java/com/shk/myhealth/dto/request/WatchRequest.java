package com.shk.myhealth.dto.request;

import com.shk.myhealth.config.Limits;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Body of {@code PUT /api/v1/days/{date}/watch}.
 *
 * @param activeKcal the active calories of the complete day, without resting
 */
public record WatchRequest(
		@NotNull @Min(1) @Max(Limits.MAX_ACTIVE_KCAL) Integer activeKcal,
		@NotNull Long version) {
}
