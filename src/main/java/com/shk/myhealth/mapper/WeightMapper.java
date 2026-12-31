package com.shk.myhealth.mapper;

import java.math.BigDecimal;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.shk.myhealth.dto.request.BodyCompositionRequest;
import com.shk.myhealth.dto.request.WeightCreateRequest;
import com.shk.myhealth.dto.request.WeightUpdateRequest;
import com.shk.myhealth.dto.response.BodyCompositionResponse;
import com.shk.myhealth.dto.response.BodyPercents;
import com.shk.myhealth.dto.response.WeightResponse;
import com.shk.myhealth.entity.BodyComposition;
import com.shk.myhealth.entity.Weight;

@Mapper
public interface WeightMapper {

	@Mapping(target = "composition", source = "machineValues")
	WeightResponse toResponse(Weight weight, BigDecimal bmi, BodyCompositionResponse machineValues);

	BodyCompositionResponse toResponse(BodyComposition composition, BodyPercents percents, boolean addsUp);

	/** The user, the machine's values and the managed fields are set by the service or JPA. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "composition", ignore = true)
	@Mapping(target = "version", ignore = true)
	Weight toEntity(WeightCreateRequest request);

	/** The request's version is only checked by the service, never copied. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "composition", ignore = true)
	@Mapping(target = "version", ignore = true)
	void update(WeightUpdateRequest request, @MappingTarget Weight weight);

	/** @param kilosOfFat calculated when the request has the fat in percent */
	@Mapping(target = "fatKilos", source = "kilosOfFat")
	BodyComposition toEntity(BodyCompositionRequest request, BigDecimal kilosOfFat);
}
