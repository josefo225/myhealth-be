package com.shk.myhealth.dto.request;

import com.shk.myhealth.entity.StrengthExercise;

/** Body of {@code POST /api/v1/strength-sessions/{date}/exercises}: a fixed exercise or an own one, not both. */
public record StrengthSessionExerciseCreateRequest(StrengthExercise exercise, Long ownExerciseId) {
}
