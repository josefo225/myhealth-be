package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.entity.StrengthSessionExercise;

/** The sets come in the same query, so the number of queries is always the same. None of these lists has pages. */
public interface StrengthSessionExerciseRepository extends JpaRepository<StrengthSessionExercise, Long> {

	Optional<StrengthSessionExercise> findByIdAndSessionId(Long id, Long sessionId);

	boolean existsByOwnExerciseId(Long ownExerciseId);

	@EntityGraph(attributePaths = { "ownExercise", "sets" })
	List<StrengthSessionExercise> findBySessionIdInOrderByPosition(Collection<Long> sessionIds);

	@EntityGraph(attributePaths = { "session", "ownExercise", "sets" })
	List<StrengthSessionExercise> findByIdIn(Collection<Long> ids);

	/** Newest first, also without done sets. One of the two exercises is {@code null}. */
	@EntityGraph(attributePaths = { "session", "sets" })
	@Query("""
			SELECT e FROM StrengthSessionExercise e
			WHERE e.session.userId = :userId AND e.session.date >= :from
			    AND (e.exercise = :exercise OR e.ownExercise.id = :ownExerciseId)
			ORDER BY e.session.date DESC
			""")
	List<StrengthSessionExercise> findHistory(@Param("userId") UUID userId,
			@Param("exercise") StrengthExercise exercise, @Param("ownExerciseId") Long ownExerciseId,
			@Param("from") LocalDate from);

	/** When each exercise of the user was last in a session with some done set of it. */
	@Query("""
			SELECT e.exercise AS exercise, e.ownExercise.id AS ownExerciseId, MAX(e.session.date) AS date
			FROM StrengthSessionExercise e JOIN e.sets s
			WHERE e.session.userId = :userId AND s.done
			GROUP BY e.exercise, e.ownExercise.id
			""")
	List<StrengthLastUse> findLastUses(@Param("userId") UUID userId);

	/** For each exercise of a session, its id in the last session before it with some done set of that exercise. */
	@Query(value = """
			SELECT last.id
			FROM myhealth.strength_session current
			JOIN myhealth.strength_session_exercise c ON c.session_id = current.id
			CROSS JOIN LATERAL (
			    SELECT e.id
			    FROM myhealth.strength_session s
			    JOIN myhealth.strength_session_exercise e ON e.session_id = s.id
			    WHERE s.user_id = current.user_id AND s.date < current.date
			        AND (e.exercise = c.exercise OR e.own_exercise_id = c.own_exercise_id)
			        AND EXISTS (SELECT 1 FROM myhealth.strength_set t WHERE t.session_exercise_id = e.id AND t.done)
			    ORDER BY s.date DESC
			    LIMIT 1) last
			WHERE current.id = :sessionId
			""", nativeQuery = true)
	List<Long> findLastTimes(@Param("sessionId") Long sessionId);

	/** With their sets. */
	@Modifying
	@Query("DELETE FROM StrengthSessionExercise e WHERE e.session.id = :sessionId")
	void deleteOfSession(@Param("sessionId") Long sessionId);
}
