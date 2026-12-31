package com.shk.myhealth.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.shk.myhealth.dto.response.PlanDayResponse;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.PlanItem;

@Mapper
public interface PlanMapper {

	@Mapping(target = "food", source = "item.foodAmount.food")
	@Mapping(target = "amount", expression = "java(item.foodAmount() == null ? null : item.foodAmount().roundedAmount())")
	@Mapping(target = "portion", source = "item.foodAmount.portion")
	PlanDayResponse.Item toResponse(PlanItem item, Nutrients nutrients);
}
