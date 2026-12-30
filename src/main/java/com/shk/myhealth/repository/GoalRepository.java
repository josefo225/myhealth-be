package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.shk.myhealth.entity.Goal;

public interface GoalRepository extends JpaRepository<Goal, Long>, JpaSpecificationExecutor<Goal> {

	/** The current goal: the last one that started. */
	Optional<Goal> findFirstByUserIdOrderByStartDateDesc(UUID userId);

	Optional<Goal> findByUserIdAndStartDate(UUID userId, LocalDate startDate);

	/** All the user's goals. A Specification keeps unknown sort properties a 400. */
	default Page<Goal> search(UUID userId, Pageable pageable) {
		return findAll((root, query, cb) -> cb.equal(root.get("userId"), userId), pageable);
	}
}
