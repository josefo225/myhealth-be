package com.shk.myhealth.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.OptimisticLock;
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
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** An exercise of a strength session with its sets: a fixed one or one of the user's, never both. */
@Entity
@Table(name = "strength_session_exercise")
@EntityListeners(AuditingEntityListener.class)
public class StrengthSessionExercise {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "session_id", updatable = false)
	private StrengthSession session;

	/** Another order doesn't raise the version: the sets can be saved at the same time. */
	@OptimisticLock(excluded = true)
	private int position;

	/** {@code null} when it is one of the user's. */
	@Enumerated(EnumType.STRING)
	@JdbcType(PostgreSQLEnumJdbcType.class)
	@Column(columnDefinition = "strength_exercise", updatable = false)
	private StrengthExercise exercise;

	/** {@code null} when it is a fixed one. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "own_exercise_id", updatable = false)
	private OwnStrengthExercise ownExercise;

	@ElementCollection
	@CollectionTable(name = "strength_set", joinColumns = @JoinColumn(name = "session_exercise_id"))
	@OrderColumn(name = "position")
	private List<StrengthSet> sets = new ArrayList<>();

	/** Of the sets, which are saved together. */
	@Version
	private long version;

	@CreatedDate
	@Column(updatable = false)
	private Instant createdAt;

	/** Changes with the order too, so it can't raise the version either. */
	@OptimisticLock(excluded = true)
	@LastModifiedDate
	private Instant updatedAt;

	@OptimisticLock(excluded = true)
	@LastModifiedBy
	private String updatedBy;

	public StrengthType getType() {
		return exercise == null ? ownExercise.getType() : exercise.getType();
	}

	public MuscleGroup getMuscleGroup() {
		return exercise == null ? ownExercise.getMuscleGroup() : exercise.getMuscleGroup();
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public StrengthSession getSession() {
		return session;
	}

	public void setSession(StrengthSession session) {
		this.session = session;
	}

	public int getPosition() {
		return position;
	}

	public void setPosition(int position) {
		this.position = position;
	}

	public StrengthExercise getExercise() {
		return exercise;
	}

	public void setExercise(StrengthExercise exercise) {
		this.exercise = exercise;
	}

	public OwnStrengthExercise getOwnExercise() {
		return ownExercise;
	}

	public void setOwnExercise(OwnStrengthExercise ownExercise) {
		this.ownExercise = ownExercise;
	}

	public List<StrengthSet> getSets() {
		return sets;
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
