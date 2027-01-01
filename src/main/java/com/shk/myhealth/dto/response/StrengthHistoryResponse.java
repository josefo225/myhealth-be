package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.shk.myhealth.entity.StrengthSet;

/**
 * What was done of one exercise.
 *
 * @param sessions newest first, only the ones with some done set of the exercise
 */
public record StrengthHistoryResponse(StrengthExerciseResponse exercise, List<Session> sessions) {

	/**
	 * @param sets   only the done ones, also the warm-up ones
	 * @param best   {@code null} when all of them are warm-up ones
	 * @param volume {@code null} when the exercise has no kilos
	 */
	public record Session(LocalDate date, List<StrengthSet> sets, StrengthSet best, BigDecimal volume) {
	}
}
