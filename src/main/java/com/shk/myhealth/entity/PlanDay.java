package com.shk.myhealth.entity;

import java.time.DayOfWeek;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A day of a user's weekly plan, which repeats every week. It exists since the first time it is saved. */
@Entity
@Table(name = "plan_day")
@EntityListeners(AuditingEntityListener.class)
public class PlanDay {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(updatable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@JdbcType(PostgreSQLEnumJdbcType.class)
	@Column(columnDefinition = "week_day", updatable = false)
	private DayOfWeek day;

	/** The items of all its meals. */
	@ElementCollection
	@CollectionTable(name = "plan_item", joinColumns = @JoinColumn(name = "plan_day_id"))
	@OrderColumn(name = "position")
	private List<PlanItem> items = new ArrayList<>();

	@ElementCollection
	@CollectionTable(name = "plan_exercise", joinColumns = @JoinColumn(name = "plan_day_id"))
	@OrderColumn(name = "position")
	private List<PlanExercise> exercises = new ArrayList<>();

	@Version
	private long version;

	@CreatedDate
	@Column(updatable = false)
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;

	@LastModifiedBy
	private String updatedBy;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public DayOfWeek getDay() {
		return day;
	}

	public void setDay(DayOfWeek day) {
		this.day = day;
	}

	public List<PlanItem> getItems() {
		return items;
	}

	public void setItems(List<PlanItem> items) {
		this.items = items;
	}

	public List<PlanExercise> getExercises() {
		return exercises;
	}

	public void setExercises(List<PlanExercise> exercises) {
		this.exercises = exercises;
	}

	public long getVersion() {
		return version;
	}

	public void setVersion(long version) {
		this.version = version;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public String getUpdatedBy() {
		return updatedBy;
	}
}
