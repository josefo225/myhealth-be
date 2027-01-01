package com.shk.myhealth.dto.response;

import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.StrengthType;

/** A strength exercise of the user. */
public record OwnStrengthExerciseResponse(Long id, String name, MuscleGroup muscleGroup, StrengthType type,
		boolean active, long version) {
}
