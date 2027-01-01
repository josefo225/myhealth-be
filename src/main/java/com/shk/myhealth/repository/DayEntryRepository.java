package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.NoRepositoryBean;

import com.shk.myhealth.entity.DayEntry;
import com.shk.myhealth.entity.RecordStatus;

import jakarta.persistence.LockModeType;

/** The same queries for the foods and the exercises of a day. */
@NoRepositoryBean
public interface DayEntryRepository<T extends DayEntry> extends JpaRepository<T, Long> {

	/** In their order: the ones of the plan, and then the added ones. */
	List<T> findByDayIdOrderById(Long dayId);

	/** Of all those days, both included. */
	List<T> findByDayUserIdAndDayDateBetween(UUID userId, LocalDate from, LocalDate to);

	/** One of the oldest day that has another status. */
	Optional<T> findFirstByDayUserIdAndStatusNotOrderByDayDate(UUID userId, RecordStatus status);

	/** Waits for the answers to these entries that are being saved, and reads them as they end. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	List<T> findWithLockByDayIdOrderById(Long dayId);

	/** The same with one. Without the lock, an answer to several of them sent after this one could win. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<T> findWithLockByIdAndDayUserIdAndDayDate(Long id, UUID userId, LocalDate date);
}
