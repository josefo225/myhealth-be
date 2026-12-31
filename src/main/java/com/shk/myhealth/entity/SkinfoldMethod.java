package com.shk.myhealth.entity;

import java.util.List;

/**
 * The methods that estimate the body fat from the skinfolds, each with the folds it needs, in the
 * order of the form. The names are the ones of the request ({@code Folds}).
 */
public enum SkinfoldMethod {
	JACKSON_POLLOCK_3(List.of("chestMm", "abdomenMm", "thighMm"), List.of("tricepsMm", "suprailiacMm", "thighMm")),
	JACKSON_POLLOCK_7(List.of("chestMm", "axillaMm", "tricepsMm", "subscapularMm", "abdomenMm", "suprailiacMm",
			"thighMm"));

	private final List<String> maleFolds;
	private final List<String> femaleFolds;

	/** The same folds for both sexes. */
	SkinfoldMethod(List<String> folds) {
		this(folds, folds);
	}

	SkinfoldMethod(List<String> maleFolds, List<String> femaleFolds) {
		this.maleFolds = maleFolds;
		this.femaleFolds = femaleFolds;
	}

	public List<String> getFolds(Sex sex) {
		return sex == Sex.MALE ? maleFolds : femaleFolds;
	}
}
