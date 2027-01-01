package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shk.myhealth.entity.StrengthSession;

import jakarta.persistence.LockModeType;

public interface StrengthSessionRepository extends JpaRepository<StrengthSession, Long> {

	Optional<StrengthSession> findByUserIdAndDate(UUID userId, LocalDate date);

	/** Every change of a session waits here for the one before, so they never mix. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<StrengthSession> findWithLockByUserIdAndDate(UUID userId, LocalDate date);

	boolean existsByUserIdAndDate(UUID userId, LocalDate date);

	Page<StrengthSession> findByUserIdOrderByDateDesc(UUID userId, Pageable pageable);

	/**
	 * Creates an empty one, unless the day already has it. Two requests at once wait for each other, and only one
	 * creates it: with a normal {@code save} the other one would fail.
	 *
	 * @return 1 when it was created, 0 when it was already there
	 */
	@Modifying
	@Query(value = """
			INSERT INTO myhealth.strength_session (user_id, date, updated_by)
			VALUES (:userId, :date, CAST(:userId AS text))
			ON CONFLICT (user_id, date) DO NOTHING
			""", nativeQuery = true)
	int createIfMissing(@Param("userId") UUID userId, @Param("date") LocalDate date);
}
