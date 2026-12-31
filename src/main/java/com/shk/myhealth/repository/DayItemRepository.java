package com.shk.myhealth.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import com.shk.myhealth.entity.DayItem;

import jakarta.persistence.LockModeType;

public interface DayItemRepository extends JpaRepository<DayItem, Long> {

	/** In their order: the ones of the plan, and then the added ones. */
	List<DayItem> findByDayIdOrderById(Long dayId);

	/** Waits for the answers to these items that are being saved, and reads them as they end. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	List<DayItem> findWithLockByDayIdOrderById(Long dayId);

	Optional<DayItem> findByIdAndDayUserIdAndDayDate(Long id, UUID userId, LocalDate date);

	/** Whether some day of the user has that food, planned or added. */
	boolean existsByDayUserIdAndFoodId(UUID userId, Long foodId);
}
