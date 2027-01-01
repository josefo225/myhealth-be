package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.request.StrengthExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthExerciseUpdateRequest;
import com.shk.myhealth.dto.response.OwnStrengthExerciseResponse;
import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.OwnStrengthExercise;
import com.shk.myhealth.entity.StrengthType;

class StrengthExerciseMapperTest {

	private final StrengthExerciseMapper mapper = Mappers.getMapper(StrengthExerciseMapper.class);

	@Test
	void aNewOneIsActiveAndItsNameIsStripped() {
		OwnStrengthExercise exercise = mapper.toEntity(
				new StrengthExerciseCreateRequest(" Zercher squat ", MuscleGroup.LEGS, StrengthType.WEIGHT));

		assertThat(mapper.toResponse(exercise)).isEqualTo(new OwnStrengthExerciseResponse(null, "Zercher squat",
				MuscleGroup.LEGS, StrengthType.WEIGHT, true, 0));
	}

	@Test
	void updateNeverCopiesTheVersionOrTheManagedFields() {
		OwnStrengthExercise exercise = new OwnStrengthExercise();
		exercise.setId(1L);
		exercise.setActive(false);
		exercise.setVersion(3);

		mapper.update(new StrengthExerciseUpdateRequest("Hang", MuscleGroup.BACK, StrengthType.TIME, 9L), exercise);

		assertThat(mapper.toResponse(exercise)).isEqualTo(
				new OwnStrengthExerciseResponse(1L, "Hang", MuscleGroup.BACK, StrengthType.TIME, false, 3));
	}
}
