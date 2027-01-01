package com.shk.myhealth.entity;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A food or a recipe in a meal of a day, with the user's answer. */
@Entity
@Table(name = "day_item")
public class DayItem extends DayEntry {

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

	@Override
	public boolean isPlanned() {
		return planned != null;
	}

	@Override
	public void clear() {
		actual = null;
		values = null;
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
}
