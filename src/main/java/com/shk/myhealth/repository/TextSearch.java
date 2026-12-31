package com.shk.myhealth.repository;

import java.util.Locale;

import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.jpa.domain.Specification;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;

/** Compares texts ignoring case and accents. */
final class TextSearch {

	private TextSearch() {
	}

	/** Rows whose {@code attribute} contains {@code value}. {@code unaccent} is in the {@code public} schema. */
	static <T> Specification<T> contains(String attribute, String value) {
		return (root, query, cb) -> cb.like(
				cb.function("public.unaccent", String.class, cb.lower(root.get(attribute))),
				unaccent(cb, likePattern(value)),
				'\\');
	}

	/** Rows whose {@code attribute} is {@code value}. */
	static <T> Specification<T> same(String attribute, String value) {
		return (root, query, cb) -> cb.equal(
				cb.function("public.unaccent", String.class, cb.lower(root.get(attribute))),
				unaccent(cb, value.toLowerCase(Locale.ROOT)));
	}

	/** A bound value: with {@code cb.literal} the text would be part of the SQL, which a database error writes in the logs. */
	private static Expression<String> unaccent(CriteriaBuilder cb, String value) {
		return cb.function("public.unaccent", String.class, ((HibernateCriteriaBuilder) cb).value(value));
	}

	/** {@code %value%} in lower case, with the user's {@code %}, {@code _} and {@code \} matched literally. */
	static String likePattern(String value) {
		String escaped = value.toLowerCase(Locale.ROOT)
				.replace("\\", "\\\\")
				.replace("%", "\\%")
				.replace("_", "\\_");
		return "%" + escaped + "%";
	}
}
