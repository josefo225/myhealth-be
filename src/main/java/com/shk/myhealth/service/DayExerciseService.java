package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayExerciseAnswerRequest;
import com.shk.myhealth.dto.request.DayExerciseCreateRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.entity.DayExercise;
import com.shk.myhealth.entity.DayRecord;
import com.shk.myhealth.entity.ExerciseRate;
import com.shk.myhealth.entity.PlanExercise;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.repository.DayExerciseRepository;
import com.shk.myhealth.repository.DayRecordRepository;

/**
 * The exercises of the daily record. Confirming one saves what its estimate uses, so the past stays as it was. Calories
 * typed by the user replace the estimate, and only the user changes them.
 */
@Service
@Transactional(readOnly = true)
public class DayExerciseService {

	private static final Logger log = LoggerFactory.getLogger(DayExerciseService.class);

	private final DayRecordRepository dayRecordRepository;
	private final DayExerciseRepository dayExerciseRepository;
	private final ExerciseService exerciseService;
	private final CurrentUser currentUser;

	public DayExerciseService(DayRecordRepository dayRecordRepository, DayExerciseRepository dayExerciseRepository,
			ExerciseService exerciseService, CurrentUser currentUser) {
		this.dayRecordRepository = dayRecordRepository;
		this.dayExerciseRepository = dayExerciseRepository;
		this.exerciseService = exerciseService;
		this.currentUser = currentUser;
	}

	/** Adds one that wasn't planned, already confirmed. */
	@Transactional
	public void add(LocalDate date, DayExerciseCreateRequest request) {
		DayRecord day = find(date);
		if (dayExerciseRepository.findByDayIdOrderById(day.getId()).stream().filter(exercise -> !exercise.isPlanned())
				.count() >= Limits.MAX_ADDED_EXERCISES) {
			throw new BusinessRuleException("day.tooManyExercises", "The day has too many added exercises",
					Map.of("max", Limits.MAX_ADDED_EXERCISES));
		}
		DayExercise exercise = new DayExercise();
		exercise.setDay(day);
		exercise.setExercise(request.exercise());
		exercise.setLevel(ExerciseService.level(request.exercise(), request.level()).name());
		confirm(exercise, request.minutes(), request.kcal(), kilos(date));
		log.info("Day exercise added: id={}", dayExerciseRepository.save(exercise).getId());
	}

	/** Confirms an exercise, changes its minutes or its calories, skips it, or takes its answer back. */
	@Transactional
	public void answer(LocalDate date, Long id, DayExerciseAnswerRequest request) {
		DayExercise exercise = findToChange(date, id);
		DayAnswers.checkVersion(exercise, request.version());
		boolean estimate = Boolean.TRUE.equals(request.estimate());
		if (request.status() == RecordStatus.CONFIRMED) {
			if (estimate && request.kcal() != null) {
				throw answerInvalid();
			}
			Integer minutes = firstOf(request.minutes(), exercise.getMinutes(), exercise.getPlannedMinutes());
			confirm(exercise, minutes, estimate ? null : firstOf(request.kcal(), exercise.getTypedKcal()), kilos(date));
		} else {
			if (request.minutes() != null || request.kcal() != null || estimate) {
				throw answerInvalid();
			}
			DayAnswers.clear(exercise, request.status());
		}
		dayExerciseRepository.flush();
		log.info("Day exercise answered: id={}", id);
	}

	/** The same answer for several exercises: all of them, or none if there is an error. */
	@Transactional
	public void answerAll(LocalDate date, DayAnswersRequest request) {
		List<DayExercise> exercises = dayExerciseRepository.findWithLockByDayIdOrderById(find(date).getId());
		BigDecimal kilos = kilos(date);
		DayAnswers.answerAll("DayExercise", exercises, request,
				exercise -> confirm(exercise, exercise.getPlannedMinutes(), null, kilos));
		dayExerciseRepository.flush();
		log.info("Day exercises answered: ids={}",
				request.items().stream().map(DayAnswersRequest.ItemVersion::id).toList());
	}

	/** Only what the user added: what was planned is skipped. */
	@Transactional
	public void delete(LocalDate date, Long id, Long version) {
		DayExercise exercise = findToChange(date, id);
		DayAnswers.checkDelete(exercise, version);
		dayExerciseRepository.delete(exercise);
		dayExerciseRepository.flush();
		log.info("Day exercise deleted: id={}", id);
	}

	/** Adds the exercises of the plan to a day, without an answer. */
	@Transactional
	public void copy(DayRecord day, List<PlanExercise> plan) {
		dayExerciseRepository.saveAll(plan.stream().map(planned -> {
			DayExercise exercise = new DayExercise();
			exercise.setDay(day);
			exercise.setExercise(planned.exercise());
			exercise.setLevel(planned.level());
			exercise.setPlannedMinutes(planned.minutes());
			exercise.setStatus(RecordStatus.PENDING);
			return exercise;
		}).toList());
	}

	/** What isn't confirmed is estimated with the current weight for that day. */
	public List<DayResponse.DayExercise> toResponse(List<DayExercise> exercises, LocalDate date) {
		BigDecimal kilos = kilos(date);
		return exercises.stream().map(exercise -> {
			BigDecimal kcal = kcal(exercise, kilos);
			return new DayResponse.DayExercise(exercise.getId(), exercise.getStatus(), exercise.getExercise(),
					exercise.getLevel(), exercise.getPlannedMinutes(), exercise.getMinutes(),
					kcal == null ? null : CalorieCalculator.rounded(kcal), exercise.getTypedKcal() != null,
					exercise.getVersion());
		}).toList();
	}

	/** Only what is confirmed counts. Not rounded. */
	static BigDecimal total(Collection<DayExercise> exercises) {
		return exercises.stream().filter(exercise -> exercise.getStatus() == RecordStatus.CONFIRMED)
				.map(exercise -> kcal(exercise, null)).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private DayRecord find(LocalDate date) {
		return dayRecordRepository.findByUserIdAndDate(currentUser.id(), date)
				.orElseThrow(() -> new ResourceNotFoundException("Day", date));
	}

	private DayExercise findToChange(LocalDate date, Long id) {
		return dayExerciseRepository.findWithLockByIdAndDayUserIdAndDayDate(id, currentUser.id(), date)
				.orElseThrow(() -> new ResourceNotFoundException("DayExercise", id));
	}

	/** {@code null} when the user has no weight up to that day. */
	private BigDecimal kilos(LocalDate date) {
		return exerciseService.weight(date).map(Weight::getKilos).orElse(null);
	}

	/** Saves the current rate, or keeps the saved one when it was already confirmed. */
	private static void confirm(DayExercise exercise, Integer minutes, Integer typedKcal, BigDecimal kilos) {
		ExerciseRate rate = rate(exercise, kilos);
		if (rate == null && typedKcal == null) {
			throw new BusinessRuleException("day.weightMissing",
					"Without a weight up to that day there is no estimate: the calories must be typed",
					Map.of("exercise", exercise.getExercise(), "date", exercise.getDay().getDate()));
		}
		exercise.setRate(rate);
		exercise.setMinutes(minutes);
		exercise.setTypedKcal(typedKcal);
		exercise.setStatus(RecordStatus.CONFIRMED);
	}

	/** The saved one, or the current one. {@code null} without a weight. */
	private static ExerciseRate rate(DayExercise exercise, BigDecimal kilos) {
		if (exercise.getRate() != null || kilos == null) {
			return exercise.getRate();
		}
		return new ExerciseRate(ExerciseService.level(exercise.getExercise(), exercise.getLevel()).met(), kilos);
	}

	/** Not rounded. {@code null} when they weren't typed and there is no weight. */
	private static BigDecimal kcal(DayExercise exercise, BigDecimal kilos) {
		if (exercise.getTypedKcal() != null) {
			return BigDecimal.valueOf(exercise.getTypedKcal());
		}
		ExerciseRate rate = rate(exercise, kilos);
		return rate == null ? null : CalorieCalculator.exercise(rate.met(), rate.kilos(),
				firstOf(exercise.getMinutes(), exercise.getPlannedMinutes()));
	}

	private static BusinessRuleException answerInvalid() {
		return new BusinessRuleException("day.exerciseAnswer",
				"The minutes and the calories are only to confirm, with typed calories or the estimate, not both",
				Map.of());
	}

	/** The first one that isn't {@code null}, or {@code null}. */
	private static Integer firstOf(Integer... values) {
		return Stream.of(values).filter(Objects::nonNull).findFirst().orElse(null);
	}
}
