package com.shk.myhealth.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.shk.myhealth.dto.request.SkinfoldCreateRequest;
import com.shk.myhealth.dto.request.SkinfoldUpdateRequest;
import com.shk.myhealth.dto.response.SkinfoldResponse;
import com.shk.myhealth.dto.response.SkinfoldResult;
import com.shk.myhealth.entity.Skinfold;

@Mapper
public interface SkinfoldMapper {

	SkinfoldResponse toResponse(Skinfold skinfold, List<SkinfoldResult> results, BigDecimal weightKilos,
			LocalDate weightDate);

	/** The user and the managed fields are set by the service or JPA. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "version", ignore = true)
	Skinfold toEntity(SkinfoldCreateRequest request);

	/** The request's version is only checked by the service, never copied. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "version", ignore = true)
	void update(SkinfoldUpdateRequest request, @MappingTarget Skinfold skinfold);
}
