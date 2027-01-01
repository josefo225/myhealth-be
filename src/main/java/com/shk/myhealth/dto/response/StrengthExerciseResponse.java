package com.shk.myhealth.dto.response;

import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.OwnStrengthExercise;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.entity.StrengthType;

/**
 * Which exercise it is, in a session or a history.
 *
 * @param exercise      the code of a fixed one, or {@code null}
 * @param ownExerciseId the id of an own one, or {@code null}
 * @param name          the current name of an own one; the frontend translates the fixed ones
 * @param active        {@code false} only in a hidden own one
 */
public record StrengthExerciseResponse(StrengthExercise exercise, Long ownExerciseId, String name,
		MuscleGroup muscleGroup, StrengthType type, boolean active) {

	public StrengthExerciseResponse(StrengthExercise exercise) {
		this(exercise, null, null, exercise.getMuscleGroup(), exercise.getType(), true);
	}

	public StrengthExerciseResponse(OwnStrengthExercise own) {
		this(null, own.getId(), own.getName(), own.getMuscleGroup(), own.getType(), own.isActive());
	}
}
