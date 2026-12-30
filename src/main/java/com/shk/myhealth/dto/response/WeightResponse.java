package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record WeightResponse(
		Long id,
		LocalDate date,
		BigDecimal kilos,
		long version) {
}
