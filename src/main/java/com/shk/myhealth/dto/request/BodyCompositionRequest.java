package com.shk.myhealth.dto.request;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.Machine;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/**
 * The machine's values in the body of a weight. Any machine accepts any of them.
 *
 * @param fatKilos   {@code fatKilos} or {@code fatPercent} is required; the service checks it
 * @param fatPercent it wins over {@code fatKilos}, which is then calculated
 */
public record BodyCompositionRequest(
		@NotNull Machine machine,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal fatKilos,
		@DecimalMin(Limits.MIN_FAT_PERCENT) @DecimalMax(Limits.MAX_FAT_PERCENT) @Digits(integer = 2, fraction = 2)
		BigDecimal fatPercent,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal fatFreeKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal waterLiters,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal proteinKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal mineralKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal muscleKilos,
		@DecimalMin(Limits.MIN_VISCERAL_FAT_LEVEL) @DecimalMax(Limits.MAX_VISCERAL_FAT_LEVEL)
		@Digits(integer = 2, fraction = 1) BigDecimal visceralFatLevel,
		@DecimalMin(Limits.MIN_RESTING_KCAL) @DecimalMax(Limits.MAX_RESTING_KCAL)
		@Digits(integer = 4, fraction = 2) BigDecimal restingKcal,
		@DecimalMin(Limits.MIN_WAIST_HIP_RATIO) @DecimalMax(Limits.MAX_WAIST_HIP_RATIO)
		@Digits(integer = 1, fraction = 2) BigDecimal waistHipRatio,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal leanLeftArmKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal leanRightArmKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal leanTrunkKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal leanLeftLegKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal leanRightLegKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal fatLeftArmKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal fatRightArmKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal fatTrunkKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal fatLeftLegKilos,
		@DecimalMin(Limits.MIN_PART_KILOS) @DecimalMax(Limits.MAX_KILOS) @Digits(integer = 3, fraction = 2)
		BigDecimal fatRightLegKilos) {
}
