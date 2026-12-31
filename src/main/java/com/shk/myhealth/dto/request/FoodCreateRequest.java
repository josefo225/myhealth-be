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
 * Body of {@code POST /api/v1/foods}: a food of the user, with the values as printed on its label.
 *
 * @param amount the grams or milliliters that {@code nutrients} are for
 */
public record FoodCreateRequest(
		@NotBlank @Size(max = Limits.MAX_FOOD_NAME) String name,
		@NotNull FoodUnit unit,
		@NotNull @DecimalMin(Limits.MIN_LABEL_AMOUNT) @DecimalMax(Limits.MAX_LABEL_AMOUNT)
		@Digits(integer = 4, fraction = 2) BigDecimal amount,
		@NotNull @Valid Nutrients nutrients,
		@NotNull @Size(max = Limits.MAX_PORTIONS) List<@NotNull @Valid Portion> portions) {

	public FoodCreateRequest {
		name = name == null ? null : name.strip();
	}
}
