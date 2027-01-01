package com.shk.myhealth.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.shk.myhealth.entity.OwnStrengthExercise;

public interface OwnStrengthExerciseRepository
		extends JpaRepository<OwnStrengthExercise, Long>, JpaSpecificationExecutor<OwnStrengthExercise> {

	Optional<OwnStrengthExercise> findByIdAndUserId(Long id, UUID userId);

	List<OwnStrengthExercise> findByUserIdOrderByName(UUID userId);

	long countByUserId(UUID userId);

	/** The user's exercises, hidden ones too, with that name, ignoring case and accents. */
	default List<OwnStrengthExercise> findSameName(UUID userId, String name) {
		Specification<OwnStrengthExercise> ofTheUser = (root, query, cb) -> cb.equal(root.get("userId"), userId);
		return findAll(ofTheUser.and(TextSearch.same("name", name)));
	}
}
