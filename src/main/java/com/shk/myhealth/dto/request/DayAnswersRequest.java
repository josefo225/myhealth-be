package com.shk.myhealth.dto.request;

import java.util.List;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.RecordStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PATCH /api/v1/days/{date}/items} and {@code .../exercises}: the same answer for several, for example a
 * whole meal.
 *
 * @param status {@code PENDING} takes the answers back
 */
public record DayAnswersRequest(
		@NotNull RecordStatus status,
		@NotEmpty @Size(max = Limits.MAX_ANSWERS) List<@NotNull @Valid ItemVersion> items) {

	public record ItemVersion(@NotNull Long id, @NotNull Long version) {
	}
}
