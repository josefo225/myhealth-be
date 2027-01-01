package com.shk.myhealth.dto.request;

import java.util.List;

import com.shk.myhealth.config.Limits;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PUT /api/v1/strength-sessions/{date}/order}.
 *
 * @param exerciseIds the ids of all the exercises of the session, in their new order
 */
public record StrengthOrderRequest(
		@NotNull @Size(max = Limits.MAX_SESSION_EXERCISES) List<@NotNull Long> exerciseIds) {
}
