package com.shk.myhealth.dto.response;

import java.util.List;

import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.entity.StrengthType;

/**
 * All the strength exercises of a user.
 *
 * @param fixed in the order to show them; the frontend translates their names
 * @param own   by name, the hidden ones too
 */
public record StrengthExerciseListResponse(List<Fixed> fixed, List<OwnStrengthExerciseResponse> own) {

	public record Fixed(StrengthExercise exercise, MuscleGroup muscleGroup, StrengthType type) {

		public Fixed(StrengthExercise exercise) {
			this(exercise, exercise.getMuscleGroup(), exercise.getType());
		}
	}
}
