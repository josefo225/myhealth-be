package com.shk.myhealth.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import com.shk.myhealth.dto.request.GoalCreateRequest;
import com.shk.myhealth.dto.response.CurrentGoalResponse;
import com.shk.myhealth.dto.response.GoalResponse;
import com.shk.myhealth.entity.Goal;

@Mapper
public interface GoalMapper {

	GoalResponse toResponse(Goal goal);

	CurrentGoalResponse toCurrentResponse(Goal goal, int minTargetKcal, boolean belowLimit);

	/** For a new goal or today's. The service sets the user and the speed, which has a default. */
	@Mapping(target = "id", ignore = true)
	@Mapping(target = "userId", ignore = true)
	@Mapping(target = "gramsPerWeek", ignore = true)
	@Mapping(target = "version", ignore = true)
	void update(GoalCreateRequest request, @MappingTarget Goal goal);
}
