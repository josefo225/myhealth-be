package com.shk.myhealth.dto.response;

import java.time.LocalDate;
import java.util.List;

import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.OwnStrengthExercise;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.entity.StrengthType;

/**
 * All the strength exercises of a user. {@code lastUsed} is the last session with some done set of the exercise, or
 * {@code null}.
 *
 * @param fixed in the order to show them; the frontend translates their names
 * @param own   by name, the hidden ones too
 */
public record StrengthExerciseListResponse(List<Fixed> fixed, List<Own> own) {

	public record Fixed(StrengthExercise exercise, MuscleGroup muscleGroup, StrengthType type, LocalDate lastUsed) {

		public Fixed(StrengthExercise exercise, LocalDate lastUsed) {
			this(exercise, exercise.getMuscleGroup(), exercise.getType(), lastUsed);
		}
	}

	public record Own(Long id, String name, MuscleGroup muscleGroup, StrengthType type, boolean active, long version,
			LocalDate lastUsed) {

		public Own(OwnStrengthExercise own, LocalDate lastUsed) {
			this(own.getId(), own.getName(), own.getMuscleGroup(), own.getType(), own.isActive(), own.getVersion(),
					lastUsed);
		}
	}
}
