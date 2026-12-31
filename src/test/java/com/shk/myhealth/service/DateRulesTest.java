package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import org.junit.jupiter.api.Test;

class DateRulesTest {

	@Test
	void from1900ToTodayInTheFirstTimeZoneIsAccepted() {
		LocalDate today = LocalDate.now(ZoneOffset.ofHours(14));

		assertThatCode(() -> DateRules.check("skinfold", today)).doesNotThrowAnyException();
		assertThatCode(() -> DateRules.check("skinfold", LocalDate.of(1900, 1, 1))).doesNotThrowAnyException();
	}

	@Test
	void theCodeStartsWithTheResource() {
		LocalDate future = LocalDate.now(ZoneOffset.ofHours(14)).plusDays(1);
		LocalDate old = LocalDate.of(1899, 12, 31);

		assertThatThrownBy(() -> DateRules.check("skinfold", future)).extracting("code", "args")
				.containsExactly("skinfold.futureDate", Map.of("date", future));
		assertThatThrownBy(() -> DateRules.check("tapeMeasure", old)).extracting("code", "args")
				.containsExactly("tapeMeasure.dateTooOld", Map.of("date", old, "min", LocalDate.of(1900, 1, 1)));
	}
}
