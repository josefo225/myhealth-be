package com.shk.myhealth.dto.response;

import java.math.BigDecimal;

/** Each part as a percentage of the weight, with 1 decimal; {@code null} when the machine didn't give it. */
public record BodyPercents(
		BigDecimal fat,
		BigDecimal fatFree,
		BigDecimal water,
		BigDecimal protein,
		BigDecimal mineral,
		BigDecimal muscle) {
}
