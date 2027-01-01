package com.shk.myhealth.dto.request;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.StrengthType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of {@code PUT /api/v1/strength-exercises/{id}} with the version that was read. */
public record StrengthExerciseUpdateRequest(
		@NotBlank @Size(max = Limits.MAX_STRENGTH_EXERCISE_NAME) String name,
		@NotNull MuscleGroup muscleGroup,
		@NotNull StrengthType type,
		@NotNull Long version) {

	public StrengthExerciseUpdateRequest {
		name = name == null ? null : name.strip();
	}
}
