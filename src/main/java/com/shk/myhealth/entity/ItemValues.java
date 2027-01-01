package com.shk.myhealth.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;

/**
 * The name and the values of a food or a recipe at some moment.
 *
 * @param amount    in the food's unit, or in servings of the recipe
 * @param nutrients the ones of that amount
 */
@Embeddable
public record ItemValues(
		String name,
		@Column(name = "values_amount") BigDecimal amount,
		@Embedded Nutrients nutrients) {
}
