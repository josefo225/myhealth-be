package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.response.BalanceDayResponse;
import com.shk.myhealth.dto.response.BalanceDayResponse.Note;
import com.shk.myhealth.dto.response.BalanceWeekDetailResponse;
import com.shk.myhealth.dto.response.BalanceWeekResponse;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.DayAmount;
import com.shk.myhealth.entity.DayEntry;
import com.shk.myhealth.entity.DayExercise;
import com.shk.myhealth.entity.DayItem;
import com.shk.myhealth.entity.DayRecord;
import com.shk.myhealth.entity.ExerciseRate;
import com.shk.myhealth.entity.Goal;
import com.shk.myhealth.entity.ItemValues;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.repository.DayExerciseRepository;
import com.shk.myhealth.repository.DayItemRepository;
import com.shk.myhealth.repository.DayRecordRepository;
import com.shk.myhealth.repository.GoalRepository;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

/**
 * The repositories are lists here. The user is a man of 175 cm and 36 years. With 80 kg, his resting calories are
 * 10 × 80 + 6.25 × 175 − 5 × 36 + 5 = 800 + 1093.75 − 180 + 5 = 1718.75, and with 81 kg, 1728.75.
 */
@ExtendWith(MockitoExtension.class)
class BalanceServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);
	private static final LocalDate THIS_MONDAY = TODAY.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
	/** Of the last finished week. */
	private static final LocalDate MONDAY = THIS_MONDAY.minusWeeks(1);

	private final Profile profile = new Profile();
	private final List<DayRecord> days = new ArrayList<>();
	private final List<DayItem> items = new ArrayList<>();
	private final List<DayExercise> exercises = new ArrayList<>();
	private final List<Weight> weights = new ArrayList<>();
	private final List<Goal> goals = new ArrayList<>();

	@Mock
	private DayRecordRepository dayRecordRepository;
	@Mock
	private DayItemRepository dayItemRepository;
	@Mock
	private DayExerciseRepository dayExerciseRepository;
	@Mock
	private ProfileRepository profileRepository;
	@Mock
	private WeightRepository weightRepository;
	@Mock
	private GoalRepository goalRepository;
	@Mock
	private CurrentUser currentUser;
	private BalanceService service;

	@BeforeEach
	void setUp() {
		service = new BalanceService(dayRecordRepository, dayItemRepository, dayExerciseRepository, profileRepository,
				weightRepository, goalRepository, currentUser);
		profile.setSex(Sex.MALE);
		profile.setHeightCm(new BigDecimal("175"));
		profile.setBirthDate(MONDAY.minusYears(36).minusMonths(6));
		// Never used: each day has its own level.
		profile.setActivityLevel(ActivityLevel.PHYSICAL_WORK);
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
		lenient().when(goalRepository.findByUserId(USER_ID)).thenReturn(goals);
		lenient().when(dayRecordRepository.findByUserIdAndDateBetween(eq(USER_ID), any(), any()))
				.thenAnswer(call -> between(call, days, DayRecord::getDate));
		lenient().when(dayItemRepository.findByDayUserIdAndDayDateBetween(eq(USER_ID), any(), any()))
				.thenAnswer(call -> between(call, items, item -> item.getDay().getDate()));
		lenient().when(dayExerciseRepository.findByDayUserIdAndDayDateBetween(eq(USER_ID), any(), any()))
				.thenAnswer(call -> between(call, exercises, exercise -> exercise.getDay().getDate()));
		lenient().when(weightRepository.findByUserIdAndDateBetween(eq(USER_ID), any(), any()))
				.thenAnswer(call -> between(call, weights, Weight::getDate));
		lenient().when(weightRepository.findFirstByUserIdAndDateLessThanEqualOrderByDateDesc(eq(USER_ID), any()))
				.thenAnswer(call -> weights.stream().filter(weight -> !weight.getDate().isAfter(call.getArgument(1)))
						.max(Comparator.comparing(Weight::getDate)));
		lenient().when(dayItemRepository.findFirstByDayUserIdAndStatusNotOrderByDayDate(USER_ID, RecordStatus.PENDING))
				.thenAnswer(call -> first(items));
		lenient().when(
				dayExerciseRepository.findFirstByDayUserIdAndStatusNotOrderByDayDate(USER_ID, RecordStatus.PENDING))
				.thenAnswer(call -> first(exercises));
	}

	@Test
	void burnedIsRestingMovementAndExercise() {
		weight(MONDAY.minusDays(20), "80");
		DayRecord day = day(MONDAY, ActivityLevel.LIGHT_MOVEMENT);
		food(day, RecordStatus.CONFIRMED, "2000.4");
		food(day, RecordStatus.SKIPPED, "500");
		run(day, RecordStatus.CONFIRMED);

		BalanceDayResponse response = service.day(MONDAY, TODAY);

		// Resting 1718.75. Movement 0.5 × 1718.75 = 859.375. Exercise (9.3 − 1) × 80 × 0.5 = 332. In all, 2910.125.
		assertThat(response.burned()).isEqualTo(new BalanceDayResponse.Burned(2910, 1719, 859, 332, null));
		assertThat(response.eaten()).isEqualTo(new BalanceDayResponse.Eaten(2000, new BigDecimal("10.0"),
				new BigDecimal("20.0"), new BigDecimal("30.0")));
		assertThat(response.differenceKcal()).isEqualTo(-910);
		assertThat(response.counts()).isTrue();
		assertThat(response.notes()).isEmpty();
		assertThat(response.targetKcal()).isNull();
	}

	@Test
	void theWatchReplacesTheMovementAndTheExercise() {
		weight(MONDAY, "80");
		DayRecord day = day(MONDAY, ActivityLevel.LIGHT_MOVEMENT);
		food(day, RecordStatus.CONFIRMED, "2000");
		run(day, RecordStatus.CONFIRMED);
		run(day, RecordStatus.PENDING);
		assertThat(service.day(MONDAY, TODAY).notes()).containsExactly(Note.EXERCISES_PENDING);

		day.setActiveKcal(700);

		// 1718.75 + 700 = 2418.75.
		BalanceDayResponse response = service.day(MONDAY, TODAY);
		assertThat(response.burned()).isEqualTo(new BalanceDayResponse.Burned(2419, 1719, null, null, 700));
		// An exercise without an answer doesn't stop it now, but a food does.
		assertThat(response.counts()).isTrue();
		assertThat(response.pendingExercises()).isEqualTo(1);
		food(day, RecordStatus.PENDING, "100");
		assertThat(service.day(MONDAY, TODAY).counts()).isFalse();
	}

	@Test
	void thePartsAlwaysAddUpToTheTotal() {
		DayRecord day = day(MONDAY, ActivityLevel.LIGHT_MOVEMENT);
		run(day, RecordStatus.CONFIRMED);
		for (int i = 0; i < 400; i++) {
			weights.clear();
			weight(MONDAY, new BigDecimal("60").add(new BigDecimal("0.07").multiply(BigDecimal.valueOf(i))).toString());
			BalanceDayResponse.Burned burned = service.day(MONDAY, TODAY).burned();
			assertThat(burned.restingKcal() + burned.movementKcal() + burned.exerciseKcal()).isEqualTo(burned.kcal());
		}
	}

	@Test
	void theNotesSayWhyADayDoesNotCount() {
		weight(MONDAY, "80");
		assertThat(service.day(MONDAY, TODAY)).isEqualTo(
				new BalanceDayResponse(MONDAY, false, List.of(Note.NEVER_OPENED), 0, 0, null, null, null, null));

		DayRecord day = day(MONDAY, ActivityLevel.LIGHT_MOVEMENT);
		food(day, RecordStatus.PENDING, "100");
		food(day, RecordStatus.PENDING, "100");
		run(day, RecordStatus.PENDING);
		BalanceDayResponse response = service.day(MONDAY, TODAY);
		assertThat(response.notes())
				.containsExactly(Note.NOTHING_CONFIRMED, Note.FOODS_PENDING, Note.EXERCISES_PENDING);
		assertThat(response.pendingFoods()).isEqualTo(2);
		assertThat(response.pendingExercises()).isEqualTo(1);
		assertThat(response.eaten().kcal()).isZero();
		assertThat(response.counts()).isFalse();

		// Everything skipped: it has all its answers, but nothing eaten.
		items.forEach(item -> item.setStatus(RecordStatus.SKIPPED));
		exercises.forEach(exercise -> exercise.setStatus(RecordStatus.SKIPPED));
		assertThat(service.day(MONDAY, TODAY).notes()).containsExactly(Note.NOTHING_CONFIRMED);
	}

	@Test
	void todayIsShownButNeverCounts() {
		weight(TODAY, "80");
		food(day(TODAY, ActivityLevel.LIGHT_MOVEMENT), RecordStatus.CONFIRMED, "900");

		BalanceDayResponse response = service.day(TODAY, TODAY);

		assertThat(response.counts()).isFalse();
		assertThat(response.notes()).containsExactly(Note.IN_PROGRESS);
		assertThat(response.eaten().kcal()).isEqualTo(900);
		// 1.5 × 1718.75 = 2578.125, of the complete day.
		assertThat(response.burned().kcal()).isEqualTo(2578);
	}

	@Test
	void aCompleteWeek() {
		weight(MONDAY, "80");
		weight(MONDAY.plusDays(6), "81");
		goal(MONDAY.minusDays(30), 1900);
		goal(MONDAY.plusDays(2), 2100);
		DayRecord monday = day(MONDAY, ActivityLevel.LIGHT_MOVEMENT);
		food(monday, RecordStatus.CONFIRMED, "1500");
		food(monday, RecordStatus.CONFIRMED, "500");
		DayRecord tuesday = day(MONDAY.plusDays(1), ActivityLevel.LIGHT_MOVEMENT);
		food(tuesday, RecordStatus.CONFIRMED, "2200");
		run(tuesday, RecordStatus.CONFIRMED);
		DayRecord wednesday = day(MONDAY.plusDays(2), ActivityLevel.LIGHT_MOVEMENT);
		food(wednesday, RecordStatus.CONFIRMED, "1800");
		run(wednesday, RecordStatus.PENDING);
		wednesday.setActiveKcal(700);
		// Thursday has a food without an answer, Friday was never opened and on Saturday everything was skipped.
		DayRecord thursday = day(MONDAY.plusDays(3), ActivityLevel.LIGHT_MOVEMENT);
		food(thursday, RecordStatus.CONFIRMED, "9000");
		food(thursday, RecordStatus.PENDING, "100");
		food(day(MONDAY.plusDays(5), ActivityLevel.LIGHT_MOVEMENT), RecordStatus.SKIPPED, "100");
		food(day(MONDAY.plusDays(6), ActivityLevel.ON_YOUR_FEET), RecordStatus.CONFIRMED, "2401");

		BalanceWeekDetailResponse response = service.week(MONDAY, TODAY);

		assertThat(response.days()).extracting(BalanceDayResponse::counts)
				.containsExactly(true, true, true, false, false, false, true);
		assertThat(response.days()).extracting(BalanceDayResponse::targetKcal)
				.containsExactly(1900, 1900, 2100, 2100, 2100, 2100, 2100);
		// Monday 2578.125, Tuesday 2578.125 + 332 = 2910.125, Wednesday 1718.75 + 700 = 2418.75,
		// Sunday 1.6 × 1728.75 = 2766.
		assertThat(response.days()).extracting(day -> day.burned() == null ? null : day.burned().kcal())
				.containsExactly(2578, 2910, 2419, 2578, null, 2578, 2766);
		BalanceWeekResponse week = response.week();
		assertThat(week.monday()).isEqualTo(MONDAY);
		assertThat(week.sunday()).isEqualTo(MONDAY.plusDays(6));
		assertThat(week.inProgress()).isFalse();
		assertThat(week.countedDays()).isEqualTo(4);
		assertThat(week.burnedDays()).isEqualTo(4);
		// (2000 + 2200 + 1800 + 2401) / 4 = 2100.25. The nutrients: 5 foods of 10, 20 and 30 g in 4 days.
		assertThat(week.eaten()).isEqualTo(new BalanceDayResponse.Eaten(2100, new BigDecimal("12.5"),
				new BigDecimal("25.0"), new BigDecimal("37.5")));
		// (2578.125 + 2910.125 + 2418.75 + 2766) / 4 = 10673 / 4 = 2668.25.
		assertThat(week.burnedKcal()).isEqualTo(2668);
		assertThat(week.differenceKcal()).isEqualTo(-568);
		// The targets of the same four days: (1900 + 1900 + 2100 + 2100) / 4.
		assertThat(week.targetKcal()).isEqualTo(2000);
		assertThat(week.targetChanged()).isTrue();
		assertThat(week.kilos()).isEqualTo(new BigDecimal("80.50"));
		assertThat(week.weights()).isEqualTo(2);
	}

	@Test
	void aDayWithoutAWeightOnlyCountsForWhatWasEaten() {
		food(day(MONDAY, ActivityLevel.LIGHT_MOVEMENT), RecordStatus.CONFIRMED, "3000");
		food(day(MONDAY.plusDays(1), ActivityLevel.LIGHT_MOVEMENT), RecordStatus.CONFIRMED, "2000");

		BalanceDayResponse monday = service.day(MONDAY, TODAY);
		assertThat(monday.counts()).isTrue();
		assertThat(monday.notes()).containsExactly(Note.NO_WEIGHT);
		assertThat(monday.burned()).isNull();
		assertThat(monday.differenceKcal()).isNull();
		BalanceWeekResponse week = service.week(MONDAY, TODAY).week();
		assertThat(week.eaten().kcal()).isEqualTo(2500);
		assertThat(week.burnedDays()).isZero();
		assertThat(week.burnedKcal()).isNull();
		assertThat(week.differenceKcal()).isNull();

		// The first weight is on Tuesday: the difference only uses that day, 2000 − 2578.
		weight(MONDAY.plusDays(1), "80");
		week = service.week(MONDAY, TODAY).week();
		assertThat(week.countedDays()).isEqualTo(2);
		assertThat(week.burnedDays()).isEqualTo(1);
		assertThat(week.eaten().kcal()).isEqualTo(2500);
		assertThat(week.burnedKcal()).isEqualTo(2578);
		assertThat(week.differenceKcal()).isEqualTo(-578);
	}

	@Test
	void theAgeIsTheOneOfThatDay() {
		weight(MONDAY, "80");
		// 36 years from Wednesday on: 5 kcal less, and 1.5 × 5 = 7.5 with the movement.
		profile.setBirthDate(MONDAY.plusDays(2).minusYears(36));
		day(MONDAY.plusDays(1), ActivityLevel.LIGHT_MOVEMENT);
		day(MONDAY.plusDays(2), ActivityLevel.LIGHT_MOVEMENT);

		assertThat(service.day(MONDAY.plusDays(1), TODAY).burned().kcal()).isEqualTo(2586);
		assertThat(service.day(MONDAY.plusDays(2), TODAY).burned().kcal()).isEqualTo(2578);
	}

	@Test
	void anEmptyWeekHasItsTargetAndNoAverages() {
		goal(MONDAY.minusDays(30), 1900);

		BalanceWeekResponse week = service.week(MONDAY, TODAY).week();

		assertThat(week).isEqualTo(new BalanceWeekResponse(MONDAY, MONDAY.plusDays(6), false, 0, 0, null, null, null, 1900,
				false, null, 0));
	}

	@Test
	void theCurrentWeekIsInProgress() {
		BalanceWeekDetailResponse response = service.week(THIS_MONDAY, TODAY);

		assertThat(response.week().inProgress()).isTrue();
		for (BalanceDayResponse day : response.days()) {
			if (day.date().isAfter(TODAY)) {
				assertThat(day.notes()).containsExactly(Note.FUTURE);
			} else if (day.date().equals(TODAY)) {
				assertThat(day.notes()).containsExactly(Note.IN_PROGRESS, Note.NEVER_OPENED);
			} else {
				assertThat(day.notes()).containsExactly(Note.NEVER_OPENED);
			}
		}
	}

	@Test
	void aWeekCanBeInTwoYears() {
		LocalDate monday = LocalDate.of(2024, 12, 30);

		assertThat(service.week(monday, TODAY).days()).extracting(BalanceDayResponse::date).startsWith(monday)
				.endsWith(LocalDate.of(2025, 1, 5)).hasSize(7);
	}

	@Test
	void theListGoesFromTheFirstAnswerToTheCurrentWeek() {
		weight(MONDAY.minusWeeks(10), "80");
		// Five weeks: the answer is on a Sunday four weeks before the current one. The day opened before has none.
		food(day(MONDAY.minusWeeks(8), ActivityLevel.LIGHT_MOVEMENT), RecordStatus.PENDING, "100");
		run(day(THIS_MONDAY.minusWeeks(3).minusDays(1), ActivityLevel.LIGHT_MOVEMENT), RecordStatus.SKIPPED);
		food(day(MONDAY, ActivityLevel.LIGHT_MOVEMENT), RecordStatus.CONFIRMED, "2000");

		Page<BalanceWeekResponse> first = service.weeks(TODAY, PageRequest.of(0, 2));
		Page<BalanceWeekResponse> last = service.weeks(TODAY, PageRequest.of(2, 2));

		assertThat(first.getTotalElements()).isEqualTo(5);
		assertThat(first.getTotalPages()).isEqualTo(3);
		assertThat(first).extracting(BalanceWeekResponse::monday).containsExactly(THIS_MONDAY, MONDAY);
		assertThat(first).extracting(BalanceWeekResponse::inProgress).containsExactly(true, false);
		assertThat(first).extracting(BalanceWeekResponse::countedDays).containsExactly(0, 1);
		assertThat(first.getContent().get(1)).isEqualTo(service.week(MONDAY, TODAY).week());
		// The empty weeks in the middle are in the list.
		assertThat(service.weeks(TODAY, PageRequest.of(1, 2))).extracting(BalanceWeekResponse::monday)
				.containsExactly(THIS_MONDAY.minusWeeks(2), THIS_MONDAY.minusWeeks(3));
		assertThat(last).extracting(BalanceWeekResponse::monday).containsExactly(THIS_MONDAY.minusWeeks(4));
		assertThat(service.weeks(TODAY, PageRequest.of(3, 2)).getContent()).isEmpty();
		assertThat(service.weeks(TODAY, PageRequest.of(3, 2)).getTotalElements()).isEqualTo(5);
	}

	@Test
	void withoutAnswersTheListOnlyHasTheCurrentWeek() {
		assertThat(service.weeks(TODAY, PageRequest.of(0, 20))).extracting(BalanceWeekResponse::monday)
				.containsExactly(THIS_MONDAY);
	}

	@Test
	void theDatesAreChecked() {
		LocalDate old = LocalDate.now(Limits.LATEST_ZONE).minusDays(1);
		LocalDate tomorrow = TODAY.plusDays(1);

		assertRejected("balance.notToday", Map.of("today", old), () -> service.day(old, old));
		assertRejected("balance.notToday", Map.of("today", old), () -> service.weeks(old, PageRequest.of(0, 20)));
		assertRejected("balance.futureDate", Map.of("date", THIS_MONDAY.plusWeeks(1)),
				() -> service.week(THIS_MONDAY.plusWeeks(1), TODAY));
		assertThatThrownBy(() -> service.day(tomorrow, TODAY)).extracting("code").isEqualTo("balance.futureDate");
		assertRejected("balance.notMonday", Map.of("date", MONDAY.plusDays(6), "monday", MONDAY),
				() -> service.week(MONDAY.plusDays(6), TODAY));
		assertRejected("balance.dateTooOld",
				Map.of("date", LocalDate.of(1899, 12, 25), "min", Limits.OLDEST_DATE),
				() -> service.week(LocalDate.of(1899, 12, 25), TODAY));
	}

	@Test
	void itNeedsAProfile() {
		lenient().when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

		assertRejected("balance.profileMissing", Map.of(), () -> service.day(MONDAY, TODAY));
	}

	private DayRecord day(LocalDate date, ActivityLevel level) {
		DayRecord day = new DayRecord();
		day.setId(days.size() + 1L);
		day.setDate(date);
		day.setActivityLevel(level);
		days.add(day);
		return day;
	}

	/** With 10 g of protein, 20 of carbohydrates and 30 of fat. */
	private void food(DayRecord day, RecordStatus status, String kcal) {
		DayItem item = new DayItem();
		item.setDay(day);
		item.setStatus(status);
		item.setActual(new DayAmount(BigDecimal.ONE, null, null));
		item.setValues(new ItemValues("Food", BigDecimal.ONE,
				new Nutrients(new BigDecimal(kcal), BigDecimal.TEN, new BigDecimal("20"), new BigDecimal("30"))));
		items.add(item);
	}

	/** 30 minutes at 9.3 MET with 80 kg: 332 kcal. */
	private void run(DayRecord day, RecordStatus status) {
		DayExercise exercise = new DayExercise();
		exercise.setDay(day);
		exercise.setStatus(status);
		exercise.setMinutes(30);
		exercise.setRate(new ExerciseRate(new BigDecimal("9.3"), new BigDecimal("80")));
		exercises.add(exercise);
	}

	private void weight(LocalDate date, String kilos) {
		Weight weight = new Weight();
		weight.setDate(date);
		weight.setKilos(new BigDecimal(kilos));
		weights.add(weight);
	}

	private void goal(LocalDate start, int target) {
		Goal goal = new Goal();
		goal.setStartDate(start);
		goal.setTargetKcal(target);
		goals.add(goal);
	}

	private static <T> List<T> between(InvocationOnMock call, List<T> values, Function<T, LocalDate> date) {
		return values.stream().filter(value -> !date.apply(value).isBefore(call.getArgument(1))
				&& !date.apply(value).isAfter(call.getArgument(2))).toList();
	}

	private static <T extends DayEntry> Optional<T> first(List<T> entries) {
		return entries.stream().filter(entry -> entry.getStatus() != RecordStatus.PENDING)
				.min(Comparator.comparing(entry -> entry.getDay().getDate()));
	}

	private static void assertRejected(String code, Map<String, Object> args, Runnable action) {
		assertThatThrownBy(action::run).isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly(code, args);
	}
}
