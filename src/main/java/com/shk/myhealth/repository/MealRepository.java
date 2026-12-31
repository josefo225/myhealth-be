package com.shk.myhealth.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shk.myhealth.entity.Meal;

public interface MealRepository extends JpaRepository<Meal, Long> {

	List<Meal> findByUserIdOrderByPosition(UUID userId);
}
