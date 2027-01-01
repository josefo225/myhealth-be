package com.shk.myhealth.dto.request;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.StrengthType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/v1/strength-exercises}: an exercise of the user. */
public record StrengthExerciseCreateRequest(
		@NotBlank @Size(max = Limits.MAX_STRENGTH_EXERCISE_NAME) String name,
		@NotNull MuscleGroup muscleGroup,
		@NotNull StrengthType type) {

	public StrengthExerciseCreateRequest {
		name = name == null ? null : name.strip();
	}
}
