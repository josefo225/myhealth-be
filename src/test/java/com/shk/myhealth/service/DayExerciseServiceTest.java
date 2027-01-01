package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.DayAnswersRequest;
import com.shk.myhealth.dto.request.DayExerciseAnswerRequest;
import com.shk.myhealth.dto.request.DayExerciseCreateRequest;
import com.shk.myhealth.dto.response.DayResponse;
import com.shk.myhealth.entity.DayExercise;
import com.shk.myhealth.entity.DayRecord;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.entity.ExerciseRate;
import com.shk.myhealth.entity.PlanExercise;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.repository.DayExerciseRepository;
import com.shk.myhealth.repository.DayRecordRepository;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

/** The repository of the exercises is a list here, so each test reads them after changing them. */
@ExtendWith(MockitoExtension.class)
class DayExerciseServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate DATE = LocalDate.of(2026, 1, 6);

	private final DayRecord day = new DayRecord();
	private final Weight weight = new Weight();
	private final List<DayExercise> exercises = new ArrayList<>();

	@Mock
	private DayRecordRepository dayRecordRepository;
	@Mock
	private DayExerciseRepository dayExerciseRepository;
	@Mock
	private ProfileRepository profileRepository;
	@Mock
	private WeightRepository weightRepository;
	@Mock
	private CurrentUser currentUser;
	private DayExerciseService service;

	/** With 80 kg: 30 minutes of running (332 kcal) and 60 of slow walking (144 kcal), both planned. */
	@BeforeEach
	void setUp() {
		service = new DayExerciseService(dayRecordRepository, dayExerciseRepository,
				new ExerciseService(profileRepository, weightRepository, currentUser), currentUser);
		day.setId(1L);
		day.setDate(DATE);
		weight.setKilos(new BigDecimal("80"));
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(dayRecordRepository.findByUserIdAndDate(USER_ID, DATE)).thenReturn(Optional.of(day));
		hasWeight(true);
		lenient().when(dayExerciseRepository.findByDayIdOrderById(1L)).thenAnswer(call -> List.copyOf(exercises));
		lenient().when(dayExerciseRepository.findWithLockByDayIdOrderById(1L))
				.thenAnswer(call -> List.copyOf(exercises));
		lenient().when(dayExerciseRepository.findWithLockByIdAndDayUserIdAndDayDate(any(), eq(USER_ID), eq(DATE)))
				.thenAnswer(call -> exercises.stream().filter(exercise -> exercise.getId().equals(call.getArgument(0)))
						.findFirst());
		lenient().when(dayExerciseRepository.save(any())).thenAnswer(call -> save(call.getArgument(0)));
		lenient().when(dayExerciseRepository.saveAll(any())).thenAnswer(call -> {
			Collection<DayExercise> saved = call.getArgument(0);
			saved.forEach(this::save);
			return List.copyOf(saved);
		});
		lenient().doAnswer(call -> exercises.remove(call.<DayExercise>getArgument(0))).when(dayExerciseRepository)
				.delete(any());
		service.copy(day, List.of(new PlanExercise(Exercise.RUNNING, "KMH_10", 30),
				new PlanExercise(Exercise.WALKING, "SLOW", 60)));
	}

	@Test
	void whatIsPlannedIsPendingAndDoesNotCount() {
		assertThat(get(1)).isEqualTo(new DayResponse.DayExercise(1L, RecordStatus.PENDING, Exercise.RUNNING, "KMH_10", 30,
				null, 332, false, 0));
		assertThat(CalorieCalculator.rounded(DayExerciseService.total(exercises))).isZero();

		hasWeight(false);
		assertThat(get(1).kcal()).isNull();
	}

	@Test
	void whatIsConfirmedNeverChanges() {
		service.answerAll(DATE, all(RecordStatus.CONFIRMED));
		assertThat(CalorieCalculator.rounded(DayExerciseService.total(exercises))).isEqualTo(476);

		weight.setKilos(new BigDecimal("100"));
		assertThat(get(1).kcal()).isEqualTo(332);
		// Only the minutes change: the weight of that moment.
		service.answer(DATE, 1L, confirm(60, null));
		assertThat(get(1).minutes()).isEqualTo(60);
		assertThat(get(1).plannedMinutes()).isEqualTo(30);
		assertThat(get(1).kcal()).isEqualTo(664);

		service.answer(DATE, 1L, answer(RecordStatus.PENDING));
		assertThat(get(1).minutes()).isNull();
		assertThat(get(1).kcal()).isEqualTo(415);
		service.answer(DATE, 1L, answer(RecordStatus.CONFIRMED));
		assertThat(get(1).minutes()).isEqualTo(30);
		assertThat(get(1).kcal()).isEqualTo(415);
	}

	@Test
	void aNewMetDoesNotChangeWhatIsConfirmed() {
		service.answer(DATE, 1L, answer(RecordStatus.CONFIRMED));
		// As if it had been confirmed with an older version of the Compendium.
		exercises.get(0).setRate(new ExerciseRate(new BigDecimal("11"), new BigDecimal("80")));

		assertThat(get(1).kcal()).isEqualTo(400);
		service.answer(DATE, 1L, confirm(60, null));
		assertThat(get(1).kcal()).isEqualTo(800);
	}

	@Test
	void typedCaloriesStayUntilTheUserChangesThem() {
		service.answer(DATE, 1L, confirm(null, 250));
		assertThat(get(1).kcal()).isEqualTo(250);
		assertThat(get(1).kcalTyped()).isTrue();
		assertThat(get(1).minutes()).isEqualTo(30);

		service.answer(DATE, 1L, confirm(60, null));
		service.answer(DATE, 1L, answer(RecordStatus.CONFIRMED));
		assertThat(get(1).minutes()).isEqualTo(60);
		assertThat(get(1).kcal()).isEqualTo(250);

		service.answer(DATE, 1L, confirm(null, 300));
		assertThat(CalorieCalculator.rounded(DayExerciseService.total(exercises))).isEqualTo(300);

		service.answer(DATE, 1L, new DayExerciseAnswerRequest(RecordStatus.CONFIRMED, null, null, true, 0L));
		assertThat(get(1).kcal()).isEqualTo(664);
		assertThat(get(1).kcalTyped()).isFalse();
	}

	@Test
	void withoutAWeightTheCaloriesMustBeTyped() {
		hasWeight(false);
		Map<String, Object> args = Map.of("exercise", Exercise.RUNNING, "date", DATE);

		assertRejected("day.weightMissing", args, () -> service.answer(DATE, 1L, confirm(45, null)));
		assertRejected("day.weightMissing", args, () -> service.answerAll(DATE, all(RecordStatus.CONFIRMED)));
		assertRejected("day.weightMissing", args, () -> add(null));
		service.answer(DATE, 1L, confirm(45, 400));
		assertThat(get(1).kcal()).isEqualTo(400);
		assertRejected("day.weightMissing", args, () -> service.answer(DATE, 1L,
				new DayExerciseAnswerRequest(RecordStatus.CONFIRMED, null, null, true, 0L)));
		assertThat(get(1).kcal()).isEqualTo(400);

		// A weight recorded later doesn't change the typed ones, but now there is an estimate.
		hasWeight(true);
		service.answer(DATE, 1L, confirm(30, null));
		assertThat(get(1).kcal()).isEqualTo(400);
		service.answer(DATE, 1L, new DayExerciseAnswerRequest(RecordStatus.CONFIRMED, null, null, true, 0L));
		assertThat(get(1).kcal()).isEqualTo(332);
	}

	@Test
	void theMinutesAndTheCaloriesAreOnlyToConfirm() {
		for (DayExerciseAnswerRequest request : List.of(
				new DayExerciseAnswerRequest(RecordStatus.SKIPPED, 30, null, null, 0L),
				new DayExerciseAnswerRequest(RecordStatus.PENDING, null, 300, null, 0L),
				new DayExerciseAnswerRequest(RecordStatus.SKIPPED, null, null, true, 0L),
				new DayExerciseAnswerRequest(RecordStatus.CONFIRMED, null, 300, true, 0L))) {
			assertRejected("day.exerciseAnswer", Map.of(), () -> service.answer(DATE, 1L, request));
		}
	}

	@Test
	void severalAnswersKeepTheOnesAlreadyGiven() {
		service.answer(DATE, 1L, confirm(45, 400));
		exercises.get(0).setVersion(1);

		service.answerAll(DATE, all(RecordStatus.SKIPPED));
		assertThat(get(1).kcal()).isEqualTo(400);
		assertThat(get(2).status()).isEqualTo(RecordStatus.SKIPPED);

		// Taking them back deletes the typed calories, so it needs the last version.
		assertConflict(() -> service.answerAll(DATE, all(RecordStatus.PENDING)));
		exercises.get(0).setVersion(0);
		service.answerAll(DATE, all(RecordStatus.PENDING));
		assertThat(get(1).kcalTyped()).isFalse();
		assertThat(get(1).minutes()).isNull();
	}

	@Test
	void whatIsAddedIsConfirmedAndCanOnlyBeDeleted() {
		add(null);

		assertThat(get(3)).isEqualTo(new DayResponse.DayExercise(3L, RecordStatus.CONFIRMED, Exercise.RUNNING, "KMH_10",
				null, 30, 332, false, 0));
		assertRejected("day.itemNotPlanned", Map.of("id", 3L),
				() -> service.answer(DATE, 3L, answer(RecordStatus.SKIPPED)));
		assertRejected("day.itemPlanned", Map.of("id", 1L), () -> service.delete(DATE, 1L, 0L));
		assertConflict(() -> service.delete(DATE, 3L, 1L));
		service.delete(DATE, 3L, 0L);
		assertThat(exercises).hasSize(2);

		add(250);
		assertThat(get(3).kcalTyped()).isTrue();
		assertRejected("exercise.levelUnknown", Map.of("exercise", Exercise.YOGA),
				() -> service.add(DATE, new DayExerciseCreateRequest(Exercise.YOGA, "KMH_10", 30, null)));
	}

	@Test
	void theAddedExercisesHaveALimit() {
		for (int i = 0; i < Limits.MAX_ADDED_EXERCISES; i++) {
			add(null);
		}

		assertRejected("day.tooManyExercises", Map.of("max", Limits.MAX_ADDED_EXERCISES), () -> add(null));
	}

	@Test
	void whatDoesNotExistIsNotFound() {
		assertNotFound("dayExercise.notFound", () -> service.answer(DATE, 9L, answer(RecordStatus.SKIPPED)));
		assertNotFound("dayExercise.notFound", () -> service.answerAll(DATE,
				new DayAnswersRequest(RecordStatus.SKIPPED, List.of(new DayAnswersRequest.ItemVersion(9L, 0L)))));
		assertNotFound("day.notFound", () -> service.answerAll(DATE.minusDays(1), all(RecordStatus.SKIPPED)));
	}

	private void hasWeight(boolean has) {
		lenient().when(weightRepository.findFirstByUserIdAndDateLessThanEqualOrderByDateDesc(USER_ID, DATE))
				.thenReturn(has ? Optional.of(weight) : Optional.empty());
	}

	private DayExercise save(DayExercise exercise) {
		exercise.setId(exercises.isEmpty() ? 1L : exercises.getLast().getId() + 1);
		exercises.add(exercise);
		return exercise;
	}

	private DayResponse.DayExercise get(long id) {
		return service.toResponse(exercises, DATE).stream().filter(exercise -> exercise.id() == id).findFirst()
				.orElseThrow();
	}

	private void add(Integer kcal) {
		service.add(DATE, new DayExerciseCreateRequest(Exercise.RUNNING, "KMH_10", 30, kcal));
	}

	/** With the first version of every exercise. */
	private DayAnswersRequest all(RecordStatus status) {
		return new DayAnswersRequest(status, exercises.stream()
				.map(exercise -> new DayAnswersRequest.ItemVersion(exercise.getId(), 0L)).toList());
	}

	private static DayExerciseAnswerRequest answer(RecordStatus status) {
		return new DayExerciseAnswerRequest(status, null, null, null, 0L);
	}

	private static DayExerciseAnswerRequest confirm(Integer minutes, Integer kcal) {
		return new DayExerciseAnswerRequest(RecordStatus.CONFIRMED, minutes, kcal, null, 0L);
	}

	private static void assertRejected(String code, Map<String, Object> args, Runnable action) {
		assertThatThrownBy(action::run).isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly(code, args);
	}

	private static void assertNotFound(String code, Runnable action) {
		assertThatThrownBy(action::run).isInstanceOf(ResourceNotFoundException.class).extracting("code").isEqualTo(code);
	}

	private static void assertConflict(Runnable action) {
		assertThatThrownBy(action::run).isInstanceOf(ObjectOptimisticLockingFailureException.class);
	}
}
