package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.shk.myhealth.entity.StrengthSet;

/**
 * A strength session.
 *
 * @param volume    kilos × repetitions of the done sets, without the warm-up ones
 * @param exercises in their order
 * @param version   every change raises it, also in the sets: an answer with a lower one is older
 */
public record StrengthSessionResponse(LocalDate date, BigDecimal volume, List<SessionExercise> exercises,
		long version) {

	/**
	 * @param sets    all of them, in their order
	 * @param volume  {@code null} when the exercise has no kilos
	 * @param best    {@code null} without done sets, not counting the warm-up ones
	 * @param last    {@code null} when it was never done before this session
	 * @param version the one to save its sets or to remove it
	 */
	public record SessionExercise(Long id, StrengthExerciseResponse exercise, List<StrengthSet> sets,
			BigDecimal volume, StrengthSet best, LastTime last, long version) {
	}

	/** @param sets only the done ones, also the warm-up ones */
	public record LastTime(LocalDate date, List<StrengthSet> sets) {
	}
}
