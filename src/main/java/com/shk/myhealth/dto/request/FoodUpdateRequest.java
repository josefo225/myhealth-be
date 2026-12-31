package com.shk.myhealth.dto.request;

import java.math.BigDecimal;
import java.util.List;

import com.shk.myhealth.config.Limits;
import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code PUT /api/v1/foods/{id}} with the version that was read. In a USDA food, only the name and the
 * portions can be different.
 *
 * @param amount the grams or milliliters that {@code nutrients} are for
 */
public record FoodUpdateRequest(
		@NotBlank @Size(max = Limits.MAX_FOOD_NAME) String name,
		@NotNull FoodUnit unit,
		@NotNull @DecimalMin(Limits.MIN_LABEL_AMOUNT) @DecimalMax(Limits.MAX_LABEL_AMOUNT)
		@Digits(integer = 4, fraction = 2) BigDecimal amount,
		@NotNull @Valid Nutrients nutrients,
		@NotNull @Size(max = Limits.MAX_PORTIONS) List<@NotNull @Valid Portion> portions,
		@NotNull Long version) {

	public FoodUpdateRequest {
		name = name == null ? null : name.strip();
	}
}
