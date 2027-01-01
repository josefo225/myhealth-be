package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A strength session in the list.
 *
 * @param doneSets also the warm-up ones
 * @param volume   like in {@link StrengthSessionResponse}
 */
public record StrengthSessionSummaryResponse(LocalDate date, List<StrengthExerciseResponse> exercises, int doneSets,
		BigDecimal volume) {
}
