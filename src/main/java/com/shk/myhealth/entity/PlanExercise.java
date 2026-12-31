package com.shk.myhealth.entity;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * An exercise of a day of the weekly plan.
 *
 * @param level the name of one of the exercise's levels
 */
@Embeddable
public record PlanExercise(
		@Enumerated(EnumType.STRING) @JdbcType(PostgreSQLEnumJdbcType.class)
		@Column(columnDefinition = "exercise") Exercise exercise,
		String level,
		int minutes) {
}
