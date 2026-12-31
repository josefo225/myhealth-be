package com.shk.myhealth.dto.response;

import com.shk.myhealth.entity.Nutrients;

/**
 * A result of the USDA's search.
 *
 * @param collection the USDA's collection: Foundation, SR Legacy or Survey (FNDDS)
 * @param savedFood  the user's copy of this food; {@code null} when they don't have it
 */
public record UsdaFoodResponse(Long fdcId, String name, String collection, Nutrients per100, SavedFood savedFood) {

	/** @param active {@code false} = hidden */
	public record SavedFood(Long id, boolean active) {
	}
}
