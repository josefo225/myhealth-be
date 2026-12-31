package com.shk.myhealth.mapper;

import java.math.BigDecimal;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.shk.myhealth.dto.request.RecipeCreateRequest;
import com.shk.myhealth.dto.request.RecipeUpdateRequest;
import com.shk.myhealth.dto.response.RecipeResponse;
import com.shk.myhealth.dto.response.RecipeSummaryResponse;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Recipe;
import com.shk.myhealth.entity.RecipeIngredient;

@Mapper
public interface RecipeMapper {

	@Mapping(target = "ingredients", source = "ingredients")
	RecipeResponse toResponse(Recipe recipe, List<RecipeResponse.Ingredient> ingredients, Nutrients total,
			Nutrients perServing);

	/** @param amount the ingredient's, rounded */
	@Mapping(target = "amount", source = "amount")
	RecipeResponse.Ingredient toResponse(RecipeIngredient ingredient, BigDecimal amount, Nutrients nutrients);

	RecipeSummaryResponse toSummary(Recipe recipe, Nutrients perServing);

	/** The user, the ingredients and the managed fields are set by the service or JPA. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "ingredients", ignore = true)
	@Mapping(target = "active", ignore = true)
	@Mapping(target = "version", ignore = true)
	Recipe toEntity(RecipeCreateRequest request);

	/** The request's version is only checked by the service, never copied. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "ingredients", ignore = true)
	@Mapping(target = "active", ignore = true)
	@Mapping(target = "version", ignore = true)
	void update(RecipeUpdateRequest request, @MappingTarget Recipe recipe);
}
