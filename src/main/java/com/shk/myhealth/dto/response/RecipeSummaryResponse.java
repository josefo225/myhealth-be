package com.shk.myhealth.dto.response;

import com.shk.myhealth.entity.Nutrients;

/** A recipe in the list, without its ingredients. */
public record RecipeSummaryResponse(Long id, String name, int servings, Nutrients perServing, boolean active,
		long version) {
}
