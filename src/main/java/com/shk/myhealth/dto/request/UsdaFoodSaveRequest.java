package com.shk.myhealth.dto.request;

import com.shk.myhealth.config.Limits;

import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/v1/usda-foods/{fdcId}/save}.
 *
 * @param name {@code null} = the USDA's name
 */
public record UsdaFoodSaveRequest(@Size(max = Limits.MAX_FOOD_NAME) String name) {

	public UsdaFoodSaveRequest {
		name = name == null || name.isBlank() ? null : name.strip();
	}
}
