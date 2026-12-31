package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param days            the seven, from Monday to Sunday
 * @param targetKcal      of the current goal, without exercise; {@code null} when there is no goal
 * @param kilos           the last weight, used for the calories of the exercises; {@code null} when there is none
 * @param weightDate      {@code null} when there is no weight
 * @param outsideStudyAge the calories of the exercises are less reliable: the Compendium is for ages 19 to 59
 */
public record PlanResponse(List<PlanDayResponse> days, Integer targetKcal, BigDecimal kilos, LocalDate weightDate,
		boolean outsideStudyAge) {
}
