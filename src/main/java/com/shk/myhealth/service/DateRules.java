package com.shk.myhealth.service;

import java.time.LocalDate;
import java.util.Map;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.exception.BusinessRuleException;

/** The rules of the day of a measurement: at most one per day, never in the future or before 1900. */
final class DateRules {

	private DateRules() {
	}

	/** @param resource start of the error code, e.g. {@code "weight"} */
	static void check(String resource, LocalDate date) {
		if (date.isBefore(Limits.OLDEST_DATE)) {
			throw new BusinessRuleException(resource + ".dateTooOld",
					"The date can't be before " + Limits.OLDEST_DATE + ": " + date,
					Map.of("date", date, "min", Limits.OLDEST_DATE));
		}
		if (date.isAfter(LocalDate.now(Limits.EARLIEST_ZONE))) {
			throw new BusinessRuleException(resource + ".futureDate", "The date is in the future: " + date,
					Map.of("date", date));
		}
	}

	/** Whether it is today somewhere in the world: the server doesn't know the user's zone. */
	static boolean isToday(LocalDate date) {
		return !date.isBefore(LocalDate.now(Limits.LATEST_ZONE)) && !date.isAfter(LocalDate.now(Limits.EARLIEST_ZONE));
	}

	static BusinessRuleException taken(String resource, LocalDate date) {
		return new BusinessRuleException(resource + ".dateTaken", "There is already a " + resource + " on " + date,
				Map.of("date", date));
	}
}
