package com.shk.myhealth.dto.response;

import java.math.BigDecimal;
import java.util.List;

import com.shk.myhealth.entity.FoodUnit;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Portion;

/**
 * @param amount    the grams or milliliters that {@code nutrients} are for, as printed on the label
 * @param per100    the same values for 100 g or 100 ml
 * @param usda      where it comes from; {@code null} in the user's own foods
 */
public record FoodResponse(
		Long id,
		String name,
		FoodUnit unit,
		BigDecimal amount,
		Nutrients nutrients,
		Nutrients per100,
		List<Portion> portions,
		UsdaSource usda,
		boolean active,
		long version) {

	/** The food's number and original name in the USDA. */
	public record UsdaSource(Long fdcId, String name) {
	}
}
