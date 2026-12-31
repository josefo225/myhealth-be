package com.shk.myhealth.mapper;

import java.math.BigDecimal;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.shk.myhealth.dto.request.TapeMeasureCreateRequest;
import com.shk.myhealth.dto.request.TapeMeasureUpdateRequest;
import com.shk.myhealth.dto.response.TapeMeasureResponse;
import com.shk.myhealth.entity.TapeMeasure;

@Mapper
public interface TapeMeasureMapper {

	TapeMeasureResponse toResponse(TapeMeasure tapeMeasure, BigDecimal waistHipRatio);

	/** The user and the managed fields are set by the service or JPA. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "version", ignore = true)
	TapeMeasure toEntity(TapeMeasureCreateRequest request);

	/** The request's version is only checked by the service, never copied. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "version", ignore = true)
	void update(TapeMeasureUpdateRequest request, @MappingTarget TapeMeasure tapeMeasure);
}
