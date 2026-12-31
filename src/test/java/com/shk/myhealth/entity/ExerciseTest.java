package com.shk.myhealth.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class ExerciseTest {

	/** The values were compared one by one with the Compendium: here only what a typing mistake would break. */
	@Test
	void theListHasNoMistakes() {
		List<Exercise.Level> all = Stream.of(Exercise.values()).flatMap(exercise -> exercise.getLevels().stream()).toList();

		assertThat(Exercise.values()).hasSize(23);
		assertThat(all).hasSize(54).allSatisfy(level -> {
			assertThat(level.name()).matches("[A-Z][A-Z0-9_]*");
			assertThat(level.met()).isGreaterThan(BigDecimal.ONE);
			assertThat(level.code()).matches("\\d{5}");
		});
		assertThat(all).extracting(Exercise.Level::code).doesNotHaveDuplicates();
		for (Exercise exercise : Exercise.values()) {
			assertThat(exercise.getLevels()).as(exercise.name()).isNotEmpty().extracting(Exercise.Level::name)
					.doesNotHaveDuplicates();
		}
	}

	@Test
	void aLevelIsOnlyFoundInItsExercise() {
		assertThat(Exercise.RUNNING.findLevel("KMH_10")).get().extracting(Exercise.Level::code).isEqualTo("12050");
		assertThat(Exercise.WALKING.findLevel("KMH_10")).isEmpty();
	}
}
