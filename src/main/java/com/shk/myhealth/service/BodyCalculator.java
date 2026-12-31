package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import com.shk.myhealth.dto.response.BodyPercents;
import com.shk.myhealth.entity.BodyComposition;

/** The formulas of the body measurements. Only numbers: no database and no user. */
final class BodyCalculator {

	private static final BigDecimal HUNDRED = new BigDecimal("100");
	/** The machine rounds each part, so they never match the weight exactly. */
	private static final BigDecimal ROUNDING_MARGIN_KILOS = new BigDecimal("0.5");

	private BodyCalculator() {
	}

	/** Body mass index: kilos / meters², with 1 decimal. */
	static BigDecimal bmi(BigDecimal kilos, BigDecimal heightCm) {
		return kilos.multiply(HUNDRED).multiply(HUNDRED).divide(heightCm.multiply(heightCm), 1, RoundingMode.HALF_UP);
	}

	/** With 2 decimals; {@code null} without one of them. */
	static BigDecimal waistHipRatio(BigDecimal waistCm, BigDecimal hipsCm) {
		return waistCm == null || hipsCm == null ? null : waistCm.divide(hipsCm, 2, RoundingMode.HALF_UP);
	}

	static BigDecimal kilos(BigDecimal percent, BigDecimal weightKilos) {
		return weightKilos.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
	}

	/** A liter of water counts as a kilo. */
	static BodyPercents percents(BodyComposition body, BigDecimal weightKilos) {
		return new BodyPercents(percent(body.fatKilos(), weightKilos), percent(body.fatFreeKilos(), weightKilos),
				percent(body.waterLiters(), weightKilos), percent(body.proteinKilos(), weightKilos),
				percent(body.mineralKilos(), weightKilos), percent(body.muscleKilos(), weightKilos));
	}

	/**
	 * Water, protein, minerals and fat make the whole weight. The muscle isn't a part: it is
	 * already in the water and the protein.
	 */
	static boolean addsUp(BodyComposition body, BigDecimal weightKilos) {
		if (body.waterLiters() == null || body.proteinKilos() == null || body.mineralKilos() == null) {
			return false;
		}
		BigDecimal total = Stream.of(body.waterLiters(), body.proteinKilos(), body.mineralKilos(), body.fatKilos())
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		return total.subtract(weightKilos).abs().compareTo(ROUNDING_MARGIN_KILOS) <= 0;
	}

	/** Every part that has kilos, by the name of its field; {@code null} when the machine didn't give it. */
	static Map<String, BigDecimal> parts(BodyComposition body) {
		Map<String, BigDecimal> parts = new LinkedHashMap<>();
		parts.put("fatKilos", body.fatKilos());
		parts.put("fatFreeKilos", body.fatFreeKilos());
		parts.put("waterLiters", body.waterLiters());
		parts.put("proteinKilos", body.proteinKilos());
		parts.put("mineralKilos", body.mineralKilos());
		parts.put("muscleKilos", body.muscleKilos());
		parts.put("leanLeftArmKilos", body.leanLeftArmKilos());
		parts.put("leanRightArmKilos", body.leanRightArmKilos());
		parts.put("leanTrunkKilos", body.leanTrunkKilos());
		parts.put("leanLeftLegKilos", body.leanLeftLegKilos());
		parts.put("leanRightLegKilos", body.leanRightLegKilos());
		parts.put("fatLeftArmKilos", body.fatLeftArmKilos());
		parts.put("fatRightArmKilos", body.fatRightArmKilos());
		parts.put("fatTrunkKilos", body.fatTrunkKilos());
		parts.put("fatLeftLegKilos", body.fatLeftLegKilos());
		parts.put("fatRightLegKilos", body.fatRightLegKilos());
		return parts;
	}

	private static BigDecimal percent(BigDecimal part, BigDecimal weightKilos) {
		return part == null ? null : part.multiply(HUNDRED).divide(weightKilos, 1, RoundingMode.HALF_UP);
	}
}
