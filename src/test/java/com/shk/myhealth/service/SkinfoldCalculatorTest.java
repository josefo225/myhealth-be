package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.shk.myhealth.dto.response.SkinfoldResult;
import com.shk.myhealth.entity.Folds;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.SkinfoldMethod;

/** The expected results were calculated apart, with the formulas of the papers. */
class SkinfoldCalculatorTest {

	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final BigDecimal KILOS = new BigDecimal("80.50");
	private static final Folds ALL_20 = all("20");

	@Test
	void bothMethodsForAMan() {
		List<SkinfoldResult> results = results(ALL_20, Sex.MALE, 30);

		assertThat(results).extracting(SkinfoldResult::method)
				.containsExactly(SkinfoldMethod.JACKSON_POLLOCK_3, SkinfoldMethod.JACKSON_POLLOCK_7);
		assertResult(results.get(0), "17.9", "82.1", "14.4", "66.1");
		assertResult(results.get(1), "20.0", "80.0", "16.1", "64.4");
	}

	@Test
	void bothMethodsForAWoman() {
		List<SkinfoldResult> results = results(ALL_20, Sex.FEMALE, 30);

		assertResult(results.get(0), "24.1", "75.9", "19.4", "61.1");
		assertResult(results.get(1), "26.7", "73.3", "21.5", "59.0");
	}

	/** Only her 3 folds, so another one in the list has no value and fails. */
	@Test
	void aWomansThreeFoldsAreTricepsSuprailiacAndThigh() {
		Folds folds = new Folds(null, null, new BigDecimal("18"), null, null, new BigDecimal("20"), new BigDecimal("22"));

		List<SkinfoldResult> results = results(folds, Sex.FEMALE, 36);

		assertThat(results).extracting(SkinfoldResult::method).containsExactly(SkinfoldMethod.JACKSON_POLLOCK_3);
		// 24.5075 %: 19.7285 of 80.5 kg
		assertResult(results.get(0), "24.5", "75.5", "19.7", "60.8");
	}

	@Test
	void onlyTheMethodsWithAllTheirFolds() {
		Folds maleFolds = male("20", "20", "20");

		assertThat(SkinfoldCalculator.methods(maleFolds, Sex.MALE)).containsExactly(SkinfoldMethod.JACKSON_POLLOCK_3);
		assertThat(SkinfoldCalculator.methods(maleFolds, Sex.FEMALE)).isEmpty();
		assertThat(results(maleFolds, Sex.FEMALE, 30)).isEmpty();
	}

	@Test
	void withoutAWeightThereAreNoKilos() {
		SkinfoldResult result = SkinfoldCalculator
				.results(ALL_20, Sex.MALE, DATE.minusYears(30), DATE, null).get(0);

		assertThat(result.fatPercent()).isNotNull();
		assertThat(result.fatKilos()).isNull();
		assertThat(result.leanKilos()).isNull();
	}

	@Test
	void theAgeIsTheOneOnThatDay() {
		// The birthday is the day after: still 61.
		LocalDate birthDate = DATE.minusYears(62).plusDays(1);

		assertThat(SkinfoldCalculator.results(ALL_20, Sex.MALE, birthDate, DATE, KILOS).get(0).outsideStudyAge())
				.isFalse();
		assertThat(SkinfoldCalculator.results(ALL_20, Sex.MALE, birthDate, DATE.plusDays(1), KILOS).get(0)
				.outsideStudyAge()).isTrue();
	}

	@Test
	void outsideTheAgesOfTheStudiesTheResultIsMarked() {
		assertThat(outsideStudyAge(Sex.MALE, 17)).isTrue();
		assertThat(outsideStudyAge(Sex.MALE, 18)).isFalse();
		assertThat(outsideStudyAge(Sex.MALE, 61)).isFalse();
		assertThat(outsideStudyAge(Sex.MALE, 62)).isTrue();
		assertThat(outsideStudyAge(Sex.FEMALE, 55)).isFalse();
		assertThat(outsideStudyAge(Sex.FEMALE, 56)).isTrue();
	}

	@Test
	void whereTheFormulaStopsWorkingThereIsNoResult() {
		// The man's formula of 3 folds turns at 258.34 mm.
		assertThat(results(male("100", "100", "58.3"), Sex.MALE, 30).get(0).outsideFormula()).isFalse();
		SkinfoldResult tooThick = results(male("100", "100", "58.4"), Sex.MALE, 30).get(0);
		assertThat(tooThick).isEqualTo(new SkinfoldResult(SkinfoldMethod.JACKSON_POLLOCK_3, null, null, null, null,
				false, true));

		// 7 folds of 2 mm at 18 would be -0.3 %.
		assertThat(results(all("2"), Sex.MALE, 18).get(1).outsideFormula()).isTrue();
	}

	private static boolean outsideStudyAge(Sex sex, int age) {
		List<SkinfoldResult> results = results(ALL_20, sex, age);
		assertThat(results.get(0).outsideStudyAge()).isEqualTo(results.get(1).outsideStudyAge());
		return results.get(0).outsideStudyAge();
	}

	private static List<SkinfoldResult> results(Folds folds, Sex sex, int age) {
		return SkinfoldCalculator.results(folds, sex, DATE.minusYears(age), DATE, KILOS);
	}

	private static void assertResult(SkinfoldResult result, String fat, String lean, String fatKilos, String leanKilos) {
		assertThat(result).isEqualTo(new SkinfoldResult(result.method(), new BigDecimal(fat), new BigDecimal(lean),
				new BigDecimal(fatKilos), new BigDecimal(leanKilos), false, false));
	}

	private static Folds male(String chest, String abdomen, String thigh) {
		return new Folds(new BigDecimal(chest), null, null, null, new BigDecimal(abdomen), null, new BigDecimal(thigh));
	}

	private static Folds all(String mm) {
		BigDecimal fold = new BigDecimal(mm);
		return new Folds(fold, fold, fold, fold, fold, fold, fold);
	}
}
