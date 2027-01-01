package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import com.shk.myhealth.entity.StrengthSet;
import com.shk.myhealth.entity.StrengthType;

/** The numbers of the sets of an exercise. Only the done ones count, without the warm-up ones. */
final class StrengthCalculator {

	/** Most kilos, and then most repetitions or seconds. */
	private static final Comparator<StrengthSet> BEST = Comparator
			.comparing(StrengthSet::kilos, Comparator.nullsFirst(Comparator.naturalOrder()))
			.thenComparing(StrengthSet::repetitions, Comparator.nullsFirst(Comparator.naturalOrder()))
			.thenComparing(StrengthSet::seconds, Comparator.nullsFirst(Comparator.naturalOrder()));

	private StrengthCalculator() {
	}

	/** Kilos × repetitions. {@code null} when the exercise has no kilos: the body weight never counts. */
	static BigDecimal volume(StrengthType type, List<StrengthSet> sets) {
		if (type != StrengthType.WEIGHT) {
			return null;
		}
		return counted(sets).map(set -> set.kilos().multiply(BigDecimal.valueOf(set.repetitions())))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	/** {@code null} when there is none. */
	static StrengthSet best(List<StrengthSet> sets) {
		return counted(sets).max(BEST).orElse(null);
	}

	private static Stream<StrengthSet> counted(List<StrengthSet> sets) {
		return sets.stream().filter(set -> set.done() && !set.warmUp());
	}
}
