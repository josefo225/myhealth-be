package com.shk.myhealth.entity;

import java.math.BigDecimal;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * What a machine printed together with the weight. Only the machine and the fat are always there.
 *
 * @param fatKilos     calculated when the machine printed the percent
 * @param fatPercent   only when it was typed, so a correction of the weight keeps it
 * @param fatFreeKilos as printed: each machine counts it in its own way
 * @param restingKcal  only information, never used for the calorie target
 */
@Embeddable
public record BodyComposition(
		@Enumerated(EnumType.STRING) @JdbcType(PostgreSQLEnumJdbcType.class) @Column(columnDefinition = "machine")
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
		BigDecimal fatRightLegKilos) {
}
