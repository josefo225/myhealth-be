package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.GoalCreateRequest;
import com.shk.myhealth.dto.response.CurrentGoalResponse;
import com.shk.myhealth.dto.response.GoalResponse;
import com.shk.myhealth.dto.response.GoalSuggestionResponse;
import com.shk.myhealth.entity.Goal;
import com.shk.myhealth.entity.GoalType;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.GoalMapper;
import com.shk.myhealth.repository.GoalRepository;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

/**
 * The current user's goals. A change always creates a new one that starts today; only today's
 * can be replaced, so the past keeps the goal it had.
 */
@Service
@Transactional(readOnly = true)
public class GoalService {

	private static final Logger log = LoggerFactory.getLogger(GoalService.class);

	private final GoalRepository goalRepository;
	private final ProfileRepository profileRepository;
	private final WeightRepository weightRepository;
	private final GoalMapper goalMapper;
	private final CurrentUser currentUser;

	public GoalService(GoalRepository goalRepository, ProfileRepository profileRepository,
			WeightRepository weightRepository, GoalMapper goalMapper, CurrentUser currentUser) {
		this.goalRepository = goalRepository;
		this.profileRepository = profileRepository;
		this.weightRepository = weightRepository;
		this.goalMapper = goalMapper;
		this.currentUser = currentUser;
	}

	/** The history, with the current goal. */
	public Page<GoalResponse> list(Pageable pageable) {
		return goalRepository.search(currentUser.id(), pageable).map(goalMapper::toResponse);
	}

	public CurrentGoalResponse current() {
		UUID userId = currentUser.id();
		Goal goal = goalRepository.findFirstByUserIdOrderByStartDateDesc(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Goal", userId));
		int minTarget = CalorieCalculator.minTarget(profile().getSex());
		return goalMapper.toCurrentResponse(goal, minTarget, goal.getTargetKcal() < minTarget);
	}

	/** @param gramsPerWeek {@code null} = the default speed (or none, to maintain) */
	public GoalSuggestionResponse suggest(GoalType type, Integer gramsPerWeek) {
		Integer speed = speed(type, gramsPerWeek);
		Profile profile = profile();
		Weight weight = lastWeight();
		BigDecimal burned = burned(profile, weight);
		CalorieCalculator.Suggestion suggestion = CalorieCalculator.suggest(burned, type, speed, profile.getSex());
		return new GoalSuggestionResponse(type, speed, burned.setScale(0, RoundingMode.HALF_UP).intValueExact(),
				suggestion.targetKcal(), CalorieCalculator.lowestTarget(burned, profile.getSex()), suggestion.limited(),
				suggestion.expectedGramsPerWeek(), weight.getKilos(), weight.getDate());
	}

	/** Saves a new goal, or replaces the one that started the same day. */
	@Transactional
	public GoalResponse create(GoalCreateRequest request) {
		Integer speed = speed(request.type(), request.gramsPerWeek());
		Profile profile = profile();
		int minTarget = CalorieCalculator.lowestTarget(burned(profile, lastWeight()), profile.getSex());
		if (request.targetKcal() < minTarget) {
			throw new BusinessRuleException("goal.targetTooLow",
					"The target can't be below " + minTarget + " kcal", Map.of("min", minTarget));
		}
		UUID userId = currentUser.id();
		Goal current = goalRepository.findFirstByUserIdOrderByStartDateDesc(userId).orElse(null);
		checkStartDate(request.startDate(), current);
		Goal goal = current != null && current.getStartDate().equals(request.startDate()) ? current : new Goal();
		goalMapper.update(request, goal);
		goal.setUserId(userId);
		goal.setGramsPerWeek(speed);
		Goal saved = goalRepository.saveAndFlush(goal);
		log.info("Goal saved: id={}", saved.getId());
		return goalMapper.toResponse(saved);
	}

	private static BigDecimal burned(Profile profile, Weight weight) {
		return CalorieCalculator.burned(profile, weight.getKilos(), LocalDate.now(ZoneOffset.UTC));
	}

	private static Integer speed(GoalType type, Integer gramsPerWeek) {
		if (type != GoalType.MAINTAIN) {
			return gramsPerWeek == null ? Limits.DEFAULT_GRAMS_PER_WEEK : gramsPerWeek;
		}
		if (gramsPerWeek != null) {
			throw new BusinessRuleException("goal.speedNotAllowed", "Maintaining the weight has no speed", Map.of());
		}
		return null;
	}

	/**
	 * It must be today somewhere in the world, and never before the current goal.
	 *
	 * @param current {@code null} when the user has no goal yet
	 */
	private static void checkStartDate(LocalDate startDate, Goal current) {
		LocalDate min = LocalDate.now(Limits.LATEST_ZONE);
		LocalDate max = LocalDate.now(Limits.EARLIEST_ZONE);
		if (startDate.isBefore(min) || startDate.isAfter(max)) {
			throw new BusinessRuleException("goal.startDateNotToday", "The goal must start today: " + startDate,
					Map.of("startDate", startDate));
		}
		if (current != null && startDate.isBefore(current.getStartDate())) {
			throw new BusinessRuleException("goal.beforeCurrent",
					"The current goal starts later: " + current.getStartDate(),
					Map.of("currentStartDate", current.getStartDate()));
		}
	}

	private Profile profile() {
		return profileRepository.findByUserId(currentUser.id()).orElseThrow(
				() -> new BusinessRuleException("goal.profileMissing", "The user has no profile yet", Map.of()));
	}

	private Weight lastWeight() {
		return weightRepository.findFirstByUserIdOrderByDateDesc(currentUser.id()).orElseThrow(
				() -> new BusinessRuleException("goal.weightMissing", "The user has no weight yet", Map.of()));
	}
}
