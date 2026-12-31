package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.shk.myhealth.entity.DayRecord;

import jakarta.persistence.LockModeType;

public interface DayRecordRepository extends JpaRepository<DayRecord, Long> {

	Optional<DayRecord> findByUserIdAndDate(UUID userId, LocalDate date);

	/** Another request that locks the same day waits until this transaction ends. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<DayRecord> findWithLockByUserIdAndDate(UUID userId, LocalDate date);

	boolean existsByUserIdAndDate(UUID userId, LocalDate date);
}
