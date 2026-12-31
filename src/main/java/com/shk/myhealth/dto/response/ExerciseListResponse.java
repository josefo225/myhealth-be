package com.shk.myhealth.dto.response;

import java.util.List;
import java.util.stream.Stream;

import com.shk.myhealth.entity.Exercise;

/** The exercises with their levels, in the order to show them, and where their values come from. */
public record ExerciseListResponse(Source source, List<Item> exercises) {

	public record Source(String name, String url) {
	}

	public record Item(Exercise exercise, List<Exercise.Level> levels) {
	}

	public static ExerciseListResponse create() {
		return new ExerciseListResponse(new Source(Exercise.SOURCE_NAME, Exercise.SOURCE_URL),
				Stream.of(Exercise.values()).map(exercise -> new Item(exercise, exercise.getLevels())).toList());
	}
}
