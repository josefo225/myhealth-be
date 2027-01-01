package com.shk.myhealth.entity;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** An exercise of a day, with the user's answer. */
@Entity
@Table(name = "day_exercise")
public class DayExercise extends DayEntry {

	@Enumerated(EnumType.STRING)
	@JdbcType(PostgreSQLEnumJdbcType.class)
	@Column(columnDefinition = "exercise")
	private Exercise exercise;

	/** The name of one of the exercise's levels. */
	private String level;

	/** What the plan said; {@code null} when the user added the exercise. */
	private Integer plannedMinutes;

	/** What the user did; {@code null} when it isn't confirmed. */
	private Integer minutes;

	/** The one when it was confirmed, so a later weight doesn't change the day; {@code null} if there was no weight. */
	@Embedded
	private ExerciseRate rate;

	/** {@code null} when the calories are the estimate. */
	private Integer typedKcal;

	@Override
	public boolean isPlanned() {
		return plannedMinutes != null;
	}

	@Override
	public void clear() {
		minutes = null;
		rate = null;
		typedKcal = null;
	}

	public Exercise getExercise() {
		return exercise;
	}

	public void setExercise(Exercise exercise) {
		this.exercise = exercise;
	}

	public String getLevel() {
		return level;
	}

	public void setLevel(String level) {
		this.level = level;
	}

	public Integer getPlannedMinutes() {
		return plannedMinutes;
	}

	public void setPlannedMinutes(Integer plannedMinutes) {
		this.plannedMinutes = plannedMinutes;
	}

	public Integer getMinutes() {
		return minutes;
	}

	public void setMinutes(Integer minutes) {
		this.minutes = minutes;
	}

	public ExerciseRate getRate() {
		return rate;
	}

	public void setRate(ExerciseRate rate) {
		this.rate = rate;
	}

	public Integer getTypedKcal() {
		return typedKcal;
	}

	public void setTypedKcal(Integer typedKcal) {
		this.typedKcal = typedKcal;
	}
}
