package com.shk.myhealth.repository;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.shk.myhealth.entity.PlanDay;

public interface PlanDayRepository extends JpaRepository<PlanDay, Long> {

	@EntityGraph(attributePaths = "items")
	List<PlanDay> findByUserId(UUID userId);

	/** Everything in one query, so another save in the middle can't mix two versions of the day. */
	@EntityGraph(attributePaths = { "items", "exercises" })
	Optional<PlanDay> findByUserIdAndDay(UUID userId, DayOfWeek day);

	/** Whether the user's plan has that food in some meal. */
	boolean existsByUserIdAndItemsFoodAmountFoodId(UUID userId, Long foodId);
}
