package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shk.myhealth.entity.Skinfold;

public interface SkinfoldRepository extends JpaRepository<Skinfold, Long>, JpaSpecificationExecutor<Skinfold> {

	Optional<Skinfold> findByIdAndUserId(Long id, UUID userId);

	boolean existsByUserIdAndDate(UUID userId, LocalDate date);

	boolean existsByUserIdAndDateAndIdNot(UUID userId, LocalDate date, Long id);

	/**
	 * The user's skinfold sessions, with optional filters. A Specification (instead of a JPQL
	 * {@code @Query}) keeps unknown sort properties a 400.
	 *
	 * @param from first day, included; {@code null} = no limit
	 * @param to   last day, included; {@code null} = no limit
	 */
	default Page<Skinfold> search(UUID userId, LocalDate from, LocalDate to, Pageable pageable) {
		List<Specification<Skinfold>> filters = new ArrayList<>();
		filters.add((root, query, cb) -> cb.equal(root.get("userId"), userId));
		if (from != null) {
			filters.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("date"), from));
		}
		if (to != null) {
			filters.add((root, query, cb) -> cb.lessThanOrEqualTo(root.get("date"), to));
		}
		return findAll(Specification.allOf(filters), pageable);
	}

	/** The user's last weight up to the day of each session. Sessions without one are not returned. */
	@Query(value = """
			SELECT s.id AS skinfoldId, w.date AS date, w.kilos AS kilos
			FROM myhealth.skinfold s
			CROSS JOIN LATERAL (
			    SELECT date, kilos
			    FROM myhealth.weight
			    WHERE user_id = s.user_id AND date <= s.date
			    ORDER BY date DESC
			    LIMIT 1) w
			WHERE s.id IN (:ids)
			""", nativeQuery = true)
	List<SkinfoldWeight> findWeights(@Param("ids") Collection<Long> ids);
}
