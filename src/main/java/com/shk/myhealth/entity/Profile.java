package com.shk.myhealth.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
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
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** The data that estimates the calories a user burns. One per user. */
@Entity
@Table(name = "profile")
@EntityListeners(AuditingEntityListener.class)
public class Profile {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(updatable = false)
	private UUID userId;

	private BigDecimal heightCm;

	private LocalDate birthDate;

	@Enumerated(EnumType.STRING)
	@JdbcType(PostgreSQLEnumJdbcType.class)
	@Column(columnDefinition = "sex")
	private Sex sex;

	@Enumerated(EnumType.STRING)
	@JdbcType(PostgreSQLEnumJdbcType.class)
	@Column(columnDefinition = "activity_level")
	private ActivityLevel activityLevel;

	/** The machines the user has. None = the app only asks for the weight. */
	@ElementCollection
	@CollectionTable(name = "profile_machine", joinColumns = @JoinColumn(name = "profile_id"))
	@Enumerated(EnumType.STRING)
	@JdbcType(PostgreSQLEnumJdbcType.class)
	@Column(name = "machine", columnDefinition = "machine")
	private Set<Machine> machines = new HashSet<>();

	/** The skinfold methods the user takes. Like the machines, they only decide what the app asks for. */
	@ElementCollection
	@CollectionTable(name = "profile_skinfold_method", joinColumns = @JoinColumn(name = "profile_id"))
	@Enumerated(EnumType.STRING)
	@JdbcType(PostgreSQLEnumJdbcType.class)
	@Column(name = "method", columnDefinition = "skinfold_method")
	private Set<SkinfoldMethod> skinfoldMethods = new HashSet<>();

	/** Whether the user takes tape measures. */
	private boolean tapeMeasures;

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

	public BigDecimal getHeightCm() {
		return heightCm;
	}

	public void setHeightCm(BigDecimal heightCm) {
		this.heightCm = heightCm;
	}

	public LocalDate getBirthDate() {
		return birthDate;
	}

	public void setBirthDate(LocalDate birthDate) {
		this.birthDate = birthDate;
	}

	public Sex getSex() {
		return sex;
	}

	public void setSex(Sex sex) {
		this.sex = sex;
	}

	public ActivityLevel getActivityLevel() {
		return activityLevel;
	}

	public void setActivityLevel(ActivityLevel activityLevel) {
		this.activityLevel = activityLevel;
	}

	public Set<Machine> getMachines() {
		return machines;
	}

	public void setMachines(Set<Machine> machines) {
		this.machines = machines;
	}

	public Set<SkinfoldMethod> getSkinfoldMethods() {
		return skinfoldMethods;
	}

	public void setSkinfoldMethods(Set<SkinfoldMethod> skinfoldMethods) {
		this.skinfoldMethods = skinfoldMethods;
	}

	public boolean isTapeMeasures() {
		return tapeMeasures;
	}

	public void setTapeMeasures(boolean tapeMeasures) {
		this.tapeMeasures = tapeMeasures;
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
