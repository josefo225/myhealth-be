package com.shk.myhealth.config;

import java.time.LocalDate;

/**
 * The values the API accepts, all in one place. The numbers are texts when a validation
 * annotation uses them ({@code @DecimalMin}). The reasons are in CLAUDE.md.
 */
public final class Limits {

	/** The health limits are only for adults. */
	public static final int MIN_AGE = 18;
	/** Only catches typing mistakes in the birth date. */
	public static final int MAX_AGE = 120;

	public static final String MIN_HEIGHT_CM = "100";
	public static final String MAX_HEIGHT_CM = "250";

	public static final String MIN_KILOS = "30";
	public static final String MAX_KILOS = "300";

	/** Only catches typing mistakes (e.g. the year 0206). */
	public static final LocalDate OLDEST_DATE = LocalDate.of(1900, 1, 1);

	private Limits() {
	}
}
