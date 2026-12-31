package com.shk.myhealth.entity;

import java.time.Instant;

import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** A food or a recipe in a meal of a day, with the user's answer. */
@Entity
@Table(name = "day_item")
@EntityListeners(AuditingEntityListener.class)
public class DayItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "day_record_id", updatable = false)
	private DayRecord day;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "meal_id")
	private Meal meal;

	/** {@code null} when it is a recipe. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "food_id")
	private Food food;

	/** {@code null} when it is a food. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "recipe_id")
	private Recipe recipe;

	@Enumerated(EnumType.STRING)
	@JdbcType(PostgreSQLEnumJdbcType.class)
	@Column(columnDefinition = "record_status")
	private RecordStatus status;

	/** What the plan said; {@code null} when the user added the item. */
	@Embedded
	@AttributeOverride(name = "amount", column = @Column(name = "planned_amount"))
	@AttributeOverride(name = "portion.name", column = @Column(name = "planned_portion_name"))
	@AttributeOverride(name = "portion.quantity", column = @Column(name = "planned_portion_quantity"))
	@AttributeOverride(name = "servings", column = @Column(name = "planned_servings"))
	private DayAmount planned;

	/** What the user had; {@code null} when it isn't confirmed. */
	@Embedded
	private DayAmount actual;

	/** The food or the recipe when it was confirmed, so a later change doesn't change the day; otherwise {@code null}. */
	@Embedded
	private ItemValues values;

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

	public DayRecord getDay() {
		return day;
	}

	public void setDay(DayRecord day) {
		this.day = day;
	}

	public Meal getMeal() {
		return meal;
	}

	public void setMeal(Meal meal) {
		this.meal = meal;
	}

	public Food getFood() {
		return food;
	}

	public void setFood(Food food) {
		this.food = food;
	}

	public Recipe getRecipe() {
		return recipe;
	}

	public void setRecipe(Recipe recipe) {
		this.recipe = recipe;
	}

	public RecordStatus getStatus() {
		return status;
	}

	public void setStatus(RecordStatus status) {
		this.status = status;
	}

	public DayAmount getPlanned() {
		return planned;
	}

	public void setPlanned(DayAmount planned) {
		this.planned = planned;
	}

	public DayAmount getActual() {
		return actual;
	}

	public void setActual(DayAmount actual) {
		this.actual = actual;
	}

	public ItemValues getValues() {
		return values;
	}

	public void setValues(ItemValues values) {
		this.values = values;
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
