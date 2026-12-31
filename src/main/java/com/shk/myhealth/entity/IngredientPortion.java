package com.shk.myhealth.entity;

import java.math.BigDecimal;

import com.shk.myhealth.config.Limits;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * How many portions of its food an ingredient or an item of the plan has, e.g. 2 x "1 slice".
 * The API sends and returns the same values.
 *
 * @param name the name of one of the food's portions
 */
@Embeddable
public record IngredientPortion(
		@Column(name = "portion_name") @NotBlank @Size(max = Limits.MAX_PORTION_NAME) String name,
		@Column(name = "portion_quantity") @NotNull @DecimalMin(Limits.MIN_PORTION_QUANTITY)
		@DecimalMax(Limits.MAX_PORTION_QUANTITY) @Digits(integer = 3, fraction = 2) BigDecimal quantity) {

	public IngredientPortion {
		name = name == null ? null : name.strip();
	}
}
