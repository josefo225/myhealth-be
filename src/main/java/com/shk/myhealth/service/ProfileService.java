package com.shk.myhealth.service;

import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.ProfileCreateRequest;
import com.shk.myhealth.dto.request.ProfileUpdateRequest;
import com.shk.myhealth.dto.response.ProfileResponse;
import com.shk.myhealth.entity.Meal;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.ProfileMapper;
import com.shk.myhealth.repository.MealRepository;
import com.shk.myhealth.repository.ProfileRepository;

/** The current user's profile: at most one. */
@Service
@Transactional(readOnly = true)
public class ProfileService {

	private static final Logger log = LoggerFactory.getLogger(ProfileService.class);

	private final ProfileRepository profileRepository;
	private final MealRepository mealRepository;
	private final ProfileMapper profileMapper;
	private final CurrentUser currentUser;

	public ProfileService(ProfileRepository profileRepository, MealRepository mealRepository,
			ProfileMapper profileMapper, CurrentUser currentUser) {
		this.profileRepository = profileRepository;
		this.mealRepository = mealRepository;
		this.profileMapper = profileMapper;
		this.currentUser = currentUser;
	}

	public ProfileResponse get() {
		return profileMapper.toResponse(find());
	}

	@Transactional
	public ProfileResponse create(ProfileCreateRequest request) {
		checkAge(request.birthDate());
		if (profileRepository.existsByUserId(currentUser.id())) {
			throw new BusinessRuleException("profile.exists", "The user already has a profile", Map.of());
		}
		Profile profile = profileMapper.toEntity(request);
		profile.setUserId(currentUser.id());
		Profile saved = profileRepository.save(profile);
		createMeals();
		log.info("Profile created: id={}", saved.getId());
		return profileMapper.toResponse(saved);
	}

	@Transactional
	public ProfileResponse update(ProfileUpdateRequest request) {
		Profile profile = find();
		// The client must send the version it loaded; otherwise someone changed it meanwhile.
		if (profile.getVersion() != request.version()) {
			throw new ObjectOptimisticLockingFailureException(Profile.class, profile.getId());
		}
		checkAge(request.birthDate());
		profileMapper.update(request, profile);
		// Flushes so the response carries the new version.
		ProfileResponse response = profileMapper.toResponse(profileRepository.saveAndFlush(profile));
		log.info("Profile updated: id={}", profile.getId());
		return response;
	}

	/** The weekly plan needs them. */
	private void createMeals() {
		List<Meal> meals = new ArrayList<>();
		for (String name : Meal.DEFAULT_NAMES) {
			Meal meal = new Meal();
			meal.setUserId(currentUser.id());
			meal.setName(name);
			meal.setPosition(meals.size());
			meals.add(meal);
		}
		mealRepository.saveAll(meals);
	}

	private Profile find() {
		UUID userId = currentUser.id();
		return profileRepository.findByUserId(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Profile", userId));
	}

	private static void checkAge(LocalDate birthDate) {
		int age = Period.between(birthDate, LocalDate.now(ZoneOffset.UTC)).getYears();
		if (age < Limits.MIN_AGE || age > Limits.MAX_AGE) {
			throw new BusinessRuleException("profile.age",
					"The age must be between " + Limits.MIN_AGE + " and " + Limits.MAX_AGE + " years",
					Map.of("min", Limits.MIN_AGE, "max", Limits.MAX_AGE));
		}
	}
}
