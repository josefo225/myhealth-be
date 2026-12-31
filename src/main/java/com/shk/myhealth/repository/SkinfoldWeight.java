package com.shk.myhealth.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Result row of {@link SkinfoldRepository#findWeights}. */
public interface SkinfoldWeight {

	Long getSkinfoldId();

	LocalDate getDate();

	BigDecimal getKilos();
}
