package com.shk.myhealth.dto.request;

import java.util.List;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.StrengthSet;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PUT /api/v1/strength-sessions/{date}/exercises/{id}/sets}.
 *
 * @param sets all the sets of the exercise, in their order; an empty list removes them
 */
public record StrengthSetsRequest(
		@NotNull @Size(max = Limits.MAX_SETS) List<@NotNull @Valid StrengthSet> sets,
		@NotNull Long version) {
}
