package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.shk.myhealth.entity.Weight;

public interface WeightRepository extends JpaRepository<Weight, Long>, JpaSpecificationExecutor<Weight> {

	Optional<Weight> findByIdAndUserId(Long id, UUID userId);

	Optional<Weight> findFirstByUserIdOrderByDateDesc(UUID userId);

	/** The last weight up to that day, included. */
	Optional<Weight> findFirstByUserIdAndDateLessThanEqualOrderByDateDesc(UUID userId, LocalDate date);

	/** Both days included. */
	List<Weight> findByUserIdAndDateBetween(UUID userId, LocalDate from, LocalDate to);

	boolean existsByUserIdAndDate(UUID userId, LocalDate date);

	boolean existsByUserIdAndDateAndIdNot(UUID userId, LocalDate date, Long id);

	/**
	 * The user's weights, with optional filters. A Specification (instead of a JPQL
	 * {@code @Query}) keeps unknown sort properties a 400.
	 *
	 * @param from first day, included; {@code null} = no limit
	 * @param to   last day, included; {@code null} = no limit
	 * @param onlyWithComposition only the ones that come from a machine
	 */
	default Page<Weight> search(UUID userId, LocalDate from, LocalDate to, boolean onlyWithComposition,
			Pageable pageable) {
		List<Specification<Weight>> filters = new ArrayList<>();
		filters.add((root, query, cb) -> cb.equal(root.get("userId"), userId));
		if (from != null) {
			filters.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("date"), from));
		}
		if (to != null) {
			filters.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("date"), to));
		}
		if (onlyWithComposition) {
			filters.add((root, query, cb) -> cb.isNotNull(root.get("composition").get("machine")));
		}
		return findAll(Specification.allOf(filters), pageable);
	}
}
