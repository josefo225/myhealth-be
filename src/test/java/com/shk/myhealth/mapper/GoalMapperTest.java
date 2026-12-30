package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.request.GoalCreateRequest;
import com.shk.myhealth.dto.response.CurrentGoalResponse;
import com.shk.myhealth.dto.response.GoalResponse;
import com.shk.myhealth.entity.Goal;
import com.shk.myhealth.entity.GoalType;

class GoalMapperTest {

	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);

	private final GoalMapper mapper = Mappers.getMapper(GoalMapper.class);

	@Test
	void updateNeverCopiesTheManagedFieldsOrTheSpeed() {
		UUID userId = UUID.randomUUID();
		Goal goal = new Goal();
		goal.setId(1L);
		goal.setUserId(userId);
		goal.setGramsPerWeek(100);
		goal.setVersion(3);

		mapper.update(new GoalCreateRequest(GoalType.LOSE, 500, 2040, DATE), goal);

		assertThat(goal.getUserId()).isEqualTo(userId);
		assertThat(goal.getVersion()).isEqualTo(3);
		assertThat(mapper.toResponse(goal)).isEqualTo(new GoalResponse(1L, GoalType.LOSE, 100, 2040, DATE));
		assertThat(mapper.toCurrentResponse(goal, 1500, true))
				.isEqualTo(new CurrentGoalResponse(1L, GoalType.LOSE, 100, 2040, DATE, 1500, true));
	}
}
