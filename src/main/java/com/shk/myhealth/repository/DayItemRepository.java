package com.shk.myhealth.repository;

import java.util.UUID;

import com.shk.myhealth.entity.DayItem;

public interface DayItemRepository extends DayEntryRepository<DayItem> {

	/** Whether some day of the user has that food, planned or added. */
	boolean existsByDayUserIdAndFoodId(UUID userId, Long foodId);
}
