package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.response.ExerciseEstimateResponse;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

/** The calories the current user burns with an exercise. */
@Service
@Transactional(readOnly = true)
public class ExerciseService {

	private final ProfileRepository profileRepository;
	private final WeightRepository weightRepository;
	private final CurrentUser currentUser;

	public ExerciseService(ProfileRepository profileRepository, WeightRepository weightRepository,
			CurrentUser currentUser) {
		this.profileRepository = profileRepository;
		this.weightRepository = weightRepository;
		this.currentUser = currentUser;
	}

	/** @param date the day of the exercise, for the weight and the age */
	public ExerciseEstimateResponse estimate(Exercise exercise, String levelName, int minutes, LocalDate date) {
		Exercise.Level level = level(exercise, levelName);
		DateRules.check("exercise", date);
		Profile profile = profileRepository.findByUserId(currentUser.id()).orElseThrow(
				() -> new BusinessRuleException("exercise.profileMissing", "The user has no profile yet", Map.of()));
		Weight weight = weight(date).orElseThrow(() -> new BusinessRuleException("exercise.weightMissing",
				"The user has no weight up to " + date, Map.of("date", date)));
		BigDecimal kcal = CalorieCalculator.exercise(level.met(), weight.getKilos(), minutes);
		return new ExerciseEstimateResponse(exercise, level.name(), minutes, date,
				CalorieCalculator.rounded(kcal), weight.getKilos(), weight.getDate(),
				CalorieCalculator.outsideStudyAge(profile, date));
	}

	/** The one for the exercises of that day: the last one up to it. */
	public Optional<Weight> weight(LocalDate date) {
		return weightRepository.findFirstByUserIdAndDateLessThanEqualOrderByDateDesc(currentUser.id(), date);
	}

	static Exercise.Level level(Exercise exercise, String name) {
		return exercise.findLevel(name).orElseThrow(() -> new BusinessRuleException("exercise.levelUnknown",
				"The exercise doesn't have that level", Map.of("exercise", exercise)));
	}
}
