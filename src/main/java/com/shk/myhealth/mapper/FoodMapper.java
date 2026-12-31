package com.shk.myhealth.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.shk.myhealth.dto.request.FoodCreateRequest;
import com.shk.myhealth.dto.request.FoodUpdateRequest;
import com.shk.myhealth.dto.response.FoodResponse;
import com.shk.myhealth.entity.Food;
import com.shk.myhealth.entity.Nutrients;

@Mapper
public interface FoodMapper {

	@Mapping(target = "name", source = "food.name")
	@Mapping(target = "usda", source = "source")
	FoodResponse toResponse(Food food, Nutrients per100, FoodResponse.UsdaSource source);

	/** The user, the USDA's data and the managed fields are set by the service or JPA. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "fdcId", ignore = true)
	@Mapping(target = "usdaName", ignore = true)
	@Mapping(target = "active", ignore = true)
	@Mapping(target = "version", ignore = true)
	Food toEntity(FoodCreateRequest request);

	/** The request's version is only checked by the service, never copied. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "fdcId", ignore = true)
	@Mapping(target = "usdaName", ignore = true)
	@Mapping(target = "active", ignore = true)
	@Mapping(target = "version", ignore = true)
	void update(FoodUpdateRequest request, @MappingTarget Food food);
}
