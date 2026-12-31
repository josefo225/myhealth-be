package com.shk.myhealth.dto.response;

import java.math.BigDecimal;

import com.shk.myhealth.entity.Machine;

/**
 * The machine's values, with the names of the request.
 *
 * @param fatPercent only when it was typed; the calculated one is in {@code percents}
 * @param addsUp     water, protein, minerals and fat are there and make the whole weight
 */
public record BodyCompositionResponse(
		Machine machine,
		BigDecimal fatKilos,
		BigDecimal fatPercent,
		BigDecimal fatFreeKilos,
		BigDecimal waterLiters,
		BigDecimal proteinKilos,
		BigDecimal mineralKilos,
		BigDecimal muscleKilos,
		BigDecimal visceralFatLevel,
		BigDecimal restingKcal,
		BigDecimal waistHipRatio,
		BigDecimal leanLeftArmKilos,
		BigDecimal leanRightArmKilos,
		BigDecimal leanTrunkKilos,
		BigDecimal leanLeftLegKilos,
		BigDecimal leanRightLegKilos,
		BigDecimal fatLeftArmKilos,
		BigDecimal fatRightArmKilos,
		BigDecimal fatTrunkKilos,
		BigDecimal fatLeftLegKilos,
		BigDecimal fatRightLegKilos,
		BodyPercents percents,
		boolean addsUp) {
}
