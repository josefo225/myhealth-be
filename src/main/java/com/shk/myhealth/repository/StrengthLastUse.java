package com.shk.myhealth.repository;

import java.time.LocalDate;

import com.shk.myhealth.entity.StrengthExercise;

/** Result row of {@link StrengthSessionExerciseRepository#findLastUses}: a fixed exercise or an own one. */
public interface StrengthLastUse {

	StrengthExercise getExercise();

	Long getOwnExerciseId();

	LocalDate getDate();
}
