package com.shk.myhealth.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class StrengthExerciseTest {

	@Test
	void theListHasTheApprovedExercises() {
		assertThat(StrengthExercise.values()).hasSize(50);
		assertThat(Stream.of(StrengthExercise.values())
				.collect(Collectors.groupingBy(StrengthExercise::getMuscleGroup, Collectors.counting())))
				.isEqualTo(Map.of(MuscleGroup.CHEST, 8L, MuscleGroup.BACK, 9L, MuscleGroup.LEGS, 13L,
						MuscleGroup.SHOULDERS, 7L, MuscleGroup.ARMS, 8L, MuscleGroup.CORE, 5L));
		assertThat(ofType(StrengthType.BODY_WEIGHT)).containsExactly(StrengthExercise.PUSH_UP, StrengthExercise.DIP,
				StrengthExercise.PULL_UP, StrengthExercise.CHIN_UP, StrengthExercise.BACK_EXTENSION,
				StrengthExercise.CRUNCH, StrengthExercise.HANGING_LEG_RAISE);
		assertThat(ofType(StrengthType.TIME)).containsExactly(StrengthExercise.PLANK, StrengthExercise.SIDE_PLANK);
	}

	/** The groups come together, in their order. */
	@Test
	void theListIsInTheOrderOfTheGroups() {
		assertThat(StrengthExercise.values()).extracting(StrengthExercise::getMuscleGroup).isSorted();
	}

	private static Stream<StrengthExercise> ofType(StrengthType type) {
		return Stream.of(StrengthExercise.values()).filter(exercise -> exercise.getType() == type);
	}
}
