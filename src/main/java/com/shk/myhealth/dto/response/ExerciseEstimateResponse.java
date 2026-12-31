package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.shk.myhealth.entity.Exercise;

/**
 * @param kcal            without the energy of resting
 * @param kilos           the last weight up to {@code date}
 * @param outsideStudyAge less reliable: the Compendium is for ages 19 to 59
 */
public record ExerciseEstimateResponse(Exercise exercise, String level, int minutes, LocalDate date, int kcal,
		BigDecimal kilos, LocalDate weightDate, boolean outsideStudyAge) {
}
