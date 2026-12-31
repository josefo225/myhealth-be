package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.response.SkinfoldResult;
import com.shk.myhealth.entity.Folds;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.SkinfoldMethod;

/**
 * The body fat from the skinfolds. Only numbers: no database and no user. The body density comes
 * from Jackson and Pollock (1978) for men and Jackson, Pollock and Ward (1980) for women, and the
 * fat from Siri (1961).
 */
final class SkinfoldCalculator {

	private static final BigDecimal HUNDRED = new BigDecimal("100");

	/** Density = base - linear × sum + squared × sum² - age × years. */
	private record Formula(BigDecimal base, BigDecimal linear, BigDecimal squared, BigDecimal age) {

		Formula(String base, String linear, String squared, String age) {
			this(new BigDecimal(base), new BigDecimal(linear), new BigDecimal(squared), new BigDecimal(age));
		}

		BigDecimal density(BigDecimal sum, int years) {
			return base.subtract(linear.multiply(sum)).add(squared.multiply(sum).multiply(sum))
					.subtract(age.multiply(BigDecimal.valueOf(years)));
		}

		/** From here on, thicker folds would give less fat. */
		boolean tooThick(BigDecimal sum) {
			return squared.multiply(sum).multiply(BigDecimal.TWO).compareTo(linear) > 0;
		}
	}

	private static final Formula MALE_3 = new Formula("1.10938", "0.0008267", "0.0000016", "0.0002574");
	private static final Formula MALE_7 = new Formula("1.112", "0.00043499", "0.00000055", "0.00028826");
	private static final Formula FEMALE_3 = new Formula("1.0994921", "0.0009929", "0.0000023", "0.0001392");
	private static final Formula FEMALE_7 = new Formula("1.097", "0.00046971", "0.00000056", "0.00012828");

	private SkinfoldCalculator() {
	}

	/** The methods that have all their folds. */
	static List<SkinfoldMethod> methods(Folds folds, Sex sex) {
		Map<String, BigDecimal> values = values(folds);
		return Stream.of(SkinfoldMethod.values())
				.filter(method -> method.getFolds(sex).stream().allMatch(name -> values.get(name) != null)).toList();
	}

	/**
	 * One result per method that has all its folds.
	 *
	 * @param date        the day of the session, for the age
	 * @param weightKilos {@code null} = the result has no kilos
	 */
	static List<SkinfoldResult> results(Folds folds, Sex sex, LocalDate birthDate, LocalDate date,
			BigDecimal weightKilos) {
		int age = Period.between(birthDate, date).getYears();
		return methods(folds, sex).stream().map(method -> result(method, folds, sex, age, weightKilos)).toList();
	}

	private static SkinfoldResult result(SkinfoldMethod method, Folds folds, Sex sex, int age,
			BigDecimal weightKilos) {
		Map<String, BigDecimal> values = values(folds);
		BigDecimal sum = method.getFolds(sex).stream().map(values::get).reduce(BigDecimal.ZERO, BigDecimal::add);
		Formula formula = formula(method, sex);
		// Siri: fat % = 495 / density - 450
		BigDecimal exactFat = new BigDecimal("495").divide(formula.density(sum, age), MathContext.DECIMAL64)
				.subtract(new BigDecimal("450"));
		BigDecimal fatPercent = round(exactFat);
		boolean outsideStudyAge = age < Limits.MIN_STUDY_AGE
				|| age > (sex == Sex.MALE ? Limits.MAX_STUDY_AGE_MALE : Limits.MAX_STUDY_AGE_FEMALE);
		if (formula.tooThick(sum) || fatPercent.signum() <= 0) {
			return new SkinfoldResult(method, null, null, null, null, outsideStudyAge, true);
		}
		BigDecimal exactFatKilos = weightKilos == null ? null
				: weightKilos.multiply(exactFat).divide(HUNDRED, MathContext.DECIMAL64);
		return new SkinfoldResult(method, fatPercent, HUNDRED.subtract(fatPercent),
				weightKilos == null ? null : round(exactFatKilos),
				weightKilos == null ? null : round(weightKilos.subtract(exactFatKilos)), outsideStudyAge, false);
	}

	private static Formula formula(SkinfoldMethod method, Sex sex) {
		return switch (method) {
			case JACKSON_POLLOCK_3 -> sex == Sex.MALE ? MALE_3 : FEMALE_3;
			case JACKSON_POLLOCK_7 -> sex == Sex.MALE ? MALE_7 : FEMALE_7;
		};
	}

	/** Each fold by the name of its field; {@code null} when it wasn't measured. */
	private static Map<String, BigDecimal> values(Folds folds) {
		Map<String, BigDecimal> values = new HashMap<>();
		values.put("chestMm", folds.chestMm());
		values.put("axillaMm", folds.axillaMm());
		values.put("tricepsMm", folds.tricepsMm());
		values.put("subscapularMm", folds.subscapularMm());
		values.put("abdomenMm", folds.abdomenMm());
		values.put("suprailiacMm", folds.suprailiacMm());
		values.put("thighMm", folds.thighMm());
		return values;
	}

	private static BigDecimal round(BigDecimal value) {
		return value.setScale(1, RoundingMode.HALF_UP);
	}
}
