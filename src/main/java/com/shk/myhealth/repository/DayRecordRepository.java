package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.shk.myhealth.entity.DayRecord;

import jakarta.persistence.LockModeType;

public interface DayRecordRepository extends JpaRepository<DayRecord, Long> {

	Optional<DayRecord> findByUserIdAndDate(UUID userId, LocalDate date);

	/** Both days included. */
	List<DayRecord> findByUserIdAndDateBetween(UUID userId, LocalDate from, LocalDate to);

	/** Another request that locks the same day waits until this transaction ends. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<DayRecord> findWithLockByUserIdAndDate(UUID userId, LocalDate date);

	boolean existsByUserIdAndDate(UUID userId, LocalDate date);
}
