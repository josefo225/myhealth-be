package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.response.BalanceDayResponse;
import com.shk.myhealth.dto.response.BalanceDayResponse.Note;
import com.shk.myhealth.dto.response.BalanceLatestResponse;
import com.shk.myhealth.dto.response.BalanceLatestResponse.NoTarget;
import com.shk.myhealth.dto.response.BalanceWeekDetailResponse;
import com.shk.myhealth.dto.response.BalanceWeekResponse;
import com.shk.myhealth.entity.DayEntry;
import com.shk.myhealth.entity.DayExercise;
import com.shk.myhealth.entity.DayItem;
import com.shk.myhealth.entity.DayRecord;
import com.shk.myhealth.entity.Goal;
import com.shk.myhealth.entity.Nutrients;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.RecordStatus;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.repository.DayExerciseRepository;
import com.shk.myhealth.repository.DayItemRepository;
import com.shk.myhealth.repository.DayRecordRepository;
import com.shk.myhealth.repository.GoalRepository;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

/**
 * What the current user ate and burned, by day and by week. It only reads: nothing calculated is saved, so correcting an
 * old weight or an old day changes its week.
 */
@Service
@Transactional(readOnly = true)
public class BalanceService {

	private static final int DAYS = 7;
	/** A smaller difference from the current target isn't suggested. */
	private static final int MIN_TARGET_CHANGE = 100;

	private final DayRecordRepository dayRecordRepository;
	private final DayItemRepository dayItemRepository;
	private final DayExerciseRepository dayExerciseRepository;
	private final ProfileRepository profileRepository;
	private final WeightRepository weightRepository;
	private final GoalRepository goalRepository;
	private final GoalService goalService;
	private final CurrentUser currentUser;

	public BalanceService(DayRecordRepository dayRecordRepository, DayItemRepository dayItemRepository,
			DayExerciseRepository dayExerciseRepository, ProfileRepository profileRepository,
			WeightRepository weightRepository, GoalRepository goalRepository, GoalService goalService,
			CurrentUser currentUser) {
		this.dayRecordRepository = dayRecordRepository;
		this.dayItemRepository = dayItemRepository;
		this.dayExerciseRepository = dayExerciseRepository;
		this.profileRepository = profileRepository;
		this.weightRepository = weightRepository;
		this.goalRepository = goalRepository;
		this.goalService = goalService;
		this.currentUser = currentUser;
	}

	/**
	 * The values of a day before rounding them, for the averages.
	 *
	 * @param eaten  {@code null} when the day was never opened
	 * @param burned {@code null} when they can't be calculated
	 * @param target {@code null} without a goal
	 * @param kilos  the weight recorded that day, or {@code null}
	 */
	private record Day(BalanceDayResponse response, Nutrients eaten, BigDecimal burned, Integer target,
			BigDecimal kilos) {
	}

	/** @param today the day of the user's device */
	public BalanceDayResponse day(LocalDate date, LocalDate today) {
		check(date, today);
		return days(date, date, today, goals()).getFirst().response();
	}

	/** The weeks from the first day with an answer to the current one, newest first. The empty ones too. */
	public Page<BalanceWeekResponse> weeks(LocalDate today, Pageable pageable) {
		checkToday(today);
		LocalDate current = monday(today);
		long total = ChronoUnit.WEEKS.between(monday(firstRecorded(today)), current) + 1;
		if (pageable.getOffset() >= total) {
			return new PageImpl<>(List.of(), pageable, total);
		}
		int size = (int) Math.min(pageable.getPageSize(), total - pageable.getOffset());
		LocalDate newest = current.minusWeeks(pageable.getOffset());
		NavigableMap<LocalDate, Goal> goals = goals();
		List<Day> days = daysForResults(newest.minusWeeks(size - 1), newest, today, goals);
		List<BalanceWeekResponse> weeks = new ArrayList<>();
		for (int i = size; i > 0; i--) {
			weeks.add(week(days.subList((i - 1) * DAYS, (i - 1 + WeekResultCalculator.WEEKS) * DAYS), today, goals));
		}
		return new PageImpl<>(weeks, pageable, total);
	}

	public BalanceWeekDetailResponse week(LocalDate monday, LocalDate today) {
		check(monday, today);
		if (monday.getDayOfWeek() != DayOfWeek.MONDAY) {
			throw new BusinessRuleException("balance.notMonday", "A week starts on Monday: " + monday,
					Map.of("date", monday, "monday", monday(monday)));
		}
		NavigableMap<LocalDate, Goal> goals = goals();
		List<Day> days = daysForResults(monday, monday, today, goals);
		return new BalanceWeekDetailResponse(week(days, today, goals),
				lastWeek(days).stream().map(Day::response).toList());
	}

	/** The last complete week, and the target that its real burned calories give for the current goal. */
	public BalanceLatestResponse latest(LocalDate today) {
		checkToday(today);
		LocalDate monday = monday(today).minusWeeks(1);
		NavigableMap<LocalDate, Goal> goals = goals();
		BalanceWeekResponse week = week(daysForResults(monday, monday, today, goals), today, goals);
		if (goals.isEmpty()) {
			return new BalanceLatestResponse(week, null, null, NoTarget.NO_GOAL);
		}
		Goal goal = goals.lastEntry().getValue();
		NoTarget noTarget = noTarget(goal, week.real(), today);
		return new BalanceLatestResponse(week,
				new BalanceLatestResponse.CurrentGoal(goal.getType(), goal.getGramsPerWeek(), goal.getTargetKcal(),
						WeekResultCalculator.countsFrom(goals, goal.getStartDate())),
				noTarget == null ? target(goal, week.real()) : null, noTarget);
	}

	/** {@code null} when the target can be calculated. */
	private static NoTarget noTarget(Goal goal, BalanceWeekResponse.Real real, LocalDate today) {
		// After a trip: it can't be replaced yet.
		if (goal.getStartDate().isAfter(today)) {
			return NoTarget.GOAL_STARTS_LATER;
		}
		if (real == null) {
			return NoTarget.NOT_ENOUGH_DATA;
		}
		// So fast, much of the change can be water (for example at the start of a diet), and not calories.
		return Math.abs(real.gramsPerWeek()) > Limits.MAX_GRAMS_PER_WEEK ? NoTarget.TOO_FAST : null;
	}

	/** Never below what the goal accepts, so the user can always choose it. */
	private BalanceLatestResponse.Target target(Goal goal, BalanceWeekResponse.Real real) {
		int minTarget = goalService.lowestTarget();
		CalorieCalculator.Suggestion suggestion = CalorieCalculator.suggest(BigDecimal.valueOf(real.burnedKcal()),
				goal.getType(), goal.getGramsPerWeek(), minTarget);
		int difference = suggestion.targetKcal() - goal.getTargetKcal();
		return new BalanceLatestResponse.Target(Math.abs(difference) >= MIN_TARGET_CHANGE, suggestion.targetKcal(),
				difference, minTarget, suggestion.limited(), suggestion.expectedGramsPerWeek());
	}

	private static void check(LocalDate date, LocalDate today) {
		checkToday(today);
		DateRules.check("balance", date);
		if (date.isAfter(today)) {
			throw new BusinessRuleException("balance.futureDate", "The date is in the future: " + date,
					Map.of("date", date));
		}
	}

	private static void checkToday(LocalDate today) {
		if (!DateRules.isToday(today)) {
			throw new BusinessRuleException("balance.notToday", "It isn't today anywhere: " + today,
					Map.of("today", today));
		}
	}

	private static LocalDate monday(LocalDate date) {
		return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
	}

	/** The first day with an answer: opening an old day by mistake doesn't make the list longer. */
	private LocalDate firstRecorded(LocalDate today) {
		UUID userId = currentUser.id();
		return Stream.<Optional<? extends DayEntry>>of(
				dayItemRepository.findFirstByDayUserIdAndStatusNotOrderByDayDate(userId, RecordStatus.PENDING),
				dayExerciseRepository.findFirstByDayUserIdAndStatusNotOrderByDayDate(userId, RecordStatus.PENDING))
				.flatMap(Optional::stream).map(entry -> entry.getDay().getDate())
				.filter(date -> date.isBefore(today)).min(LocalDate::compareTo).orElse(today);
	}

	/** By their start date. */
	private NavigableMap<LocalDate, Goal> goals() {
		NavigableMap<LocalDate, Goal> goals = new TreeMap<>();
		for (Goal goal : goalRepository.findByUserId(currentUser.id())) {
			goals.put(goal.getStartDate(), goal);
		}
		return goals;
	}

	/** The days of the weeks between those Mondays, and the ones of the weeks before that the first result uses. */
	private List<Day> daysForResults(LocalDate from, LocalDate to, LocalDate today,
			NavigableMap<LocalDate, Goal> goals) {
		return days(from.minusWeeks(WeekResultCalculator.WEEKS - 1), to.plusDays(DAYS - 1), today, goals);
	}

	/** All the days between those two, both included, always with the same number of queries. */
	private List<Day> days(LocalDate from, LocalDate to, LocalDate today, NavigableMap<LocalDate, Goal> goals) {
		UUID userId = currentUser.id();
		Profile profile = profileRepository.findByUserId(userId).orElseThrow(
				() -> new BusinessRuleException("balance.profileMissing", "The user has no profile yet", Map.of()));
		Map<LocalDate, DayRecord> records = dayRecordRepository.findByUserIdAndDateBetween(userId, from, to).stream()
				.collect(Collectors.toMap(DayRecord::getDate, Function.identity()));
		Map<Long, List<DayItem>> items = byDay(dayItemRepository.findByDayUserIdAndDayDateBetween(userId, from, to));
		Map<Long, List<DayExercise>> exercises = byDay(
				dayExerciseRepository.findByDayUserIdAndDayDateBetween(userId, from, to));
		NavigableMap<LocalDate, BigDecimal> kilos = new TreeMap<>();
		weightRepository.findFirstByUserIdAndDateLessThanEqualOrderByDateDesc(userId, from)
				.ifPresent(weight -> kilos.put(weight.getDate(), weight.getKilos()));
		for (Weight weight : weightRepository.findByUserIdAndDateBetween(userId, from, to)) {
			kilos.put(weight.getDate(), weight.getKilos());
		}
		return from.datesUntil(to.plusDays(1)).map(date -> {
			DayRecord day = records.get(date);
			Long id = day == null ? null : day.getId();
			Goal goal = lastUpTo(goals, date);
			return day(date, today, profile, day, items.getOrDefault(id, List.of()), exercises.getOrDefault(id, List.of()),
					kilos, goal == null ? null : goal.getTargetKcal());
		}).toList();
	}

	private static <T extends DayEntry> Map<Long, List<T>> byDay(List<T> entries) {
		return entries.stream().collect(Collectors.groupingBy(entry -> entry.getDay().getId()));
	}

	/** {@code null} when there is none. */
	private static <T> T lastUpTo(NavigableMap<LocalDate, T> values, LocalDate date) {
		Map.Entry<LocalDate, T> last = values.floorEntry(date);
		return last == null ? null : last.getValue();
	}

	/** @param day {@code null} when it was never opened */
	private static Day day(LocalDate date, LocalDate today, Profile profile, DayRecord day, List<DayItem> items,
			List<DayExercise> exercises, NavigableMap<LocalDate, BigDecimal> weights, Integer target) {
		BigDecimal kilos = lastUpTo(weights, date);
		Nutrients eaten = day == null ? null : NutrientCalculator.eaten(items);
		BigDecimal resting = day == null || kilos == null ? null : CalorieCalculator.resting(profile, kilos, date);
		BigDecimal burned = null;
		BalanceDayResponse.Burned burnedResponse = null;
		if (resting != null && day.getActiveKcal() != null) {
			burned = resting.add(BigDecimal.valueOf(day.getActiveKcal()));
			burnedResponse = new BalanceDayResponse.Burned(CalorieCalculator.rounded(burned),
					CalorieCalculator.rounded(resting), null, null, day.getActiveKcal());
		} else if (resting != null) {
			BigDecimal exercise = DayExerciseService.total(exercises);
			burned = resting.add(CalorieCalculator.movement(resting, day.getActivityLevel())).add(exercise);
			int total = CalorieCalculator.rounded(burned);
			int restingKcal = CalorieCalculator.rounded(resting);
			int exerciseKcal = CalorieCalculator.rounded(exercise);
			// The movement takes the difference of rounding (1 kcal at most), so the parts add up to the total.
			burnedResponse = new BalanceDayResponse.Burned(total, restingKcal, total - restingKcal - exerciseKcal,
					exerciseKcal, null);
		}
		int pendingFoods = pending(items);
		int pendingExercises = pending(exercises);
		List<Note> notes = new ArrayList<>();
		if (date.isAfter(today)) {
			notes.add(Note.FUTURE);
		} else if (date.equals(today)) {
			notes.add(Note.IN_PROGRESS);
		}
		if (day == null) {
			if (!date.isAfter(today)) {
				notes.add(Note.NEVER_OPENED);
			}
		} else {
			if (items.stream().noneMatch(item -> item.getStatus() == RecordStatus.CONFIRMED)) {
				notes.add(Note.NOTHING_CONFIRMED);
			}
			if (pendingFoods > 0) {
				notes.add(Note.FOODS_PENDING);
			}
			// The watch's calories replace the ones of the exercises, so their answers aren't needed.
			if (pendingExercises > 0 && day.getActiveKcal() == null) {
				notes.add(Note.EXERCISES_PENDING);
			}
		}
		boolean counts = notes.isEmpty();
		if (day != null && kilos == null) {
			notes.add(Note.NO_WEIGHT);
		}
		BalanceDayResponse.Eaten eatenResponse = eaten == null ? null : toResponse(eaten);
		return new Day(new BalanceDayResponse(date, counts, notes, pendingFoods, pendingExercises, eatenResponse, target,
				burnedResponse, burnedResponse == null ? null : eatenResponse.kcal() - burnedResponse.kcal()),
				eaten, burned, target, weights.get(date));
	}

	private static int pending(List<? extends DayEntry> entries) {
		return (int) entries.stream().filter(entry -> entry.getStatus() == RecordStatus.PENDING).count();
	}

	private static List<Day> lastWeek(List<Day> days) {
		return days.subList(days.size() - DAYS, days.size());
	}

	private static List<Day> counted(List<Day> week) {
		return week.stream().filter(day -> day.response().counts()).toList();
	}

	private static WeekResultCalculator.Week toWeek(List<Day> week) {
		List<Day> counted = counted(week);
		List<BigDecimal> kilos = week.stream().map(Day::kilos).filter(Objects::nonNull).toList();
		return new WeekResultCalculator.Week(week.getFirst().response().date(), counted.size(),
				counted.isEmpty() ? null : average(counted.stream().map(day -> day.eaten().kcal()).toList()),
				kilos.isEmpty() ? null : average(kilos));
	}

	/** @param allDays the seven of the week, after the ones of the weeks before that its result uses */
	private static BalanceWeekResponse week(List<Day> allDays, LocalDate today, NavigableMap<LocalDate, Goal> goals) {
		List<WeekResultCalculator.Week> weeks = new ArrayList<>();
		for (int start = 0; start < allDays.size(); start += DAYS) {
			weeks.add(toWeek(allDays.subList(start, start + DAYS)));
		}
		List<Day> days = lastWeek(allDays);
		List<Day> counted = counted(days);
		List<Day> withBurned = counted.stream().filter(day -> day.burned() != null).toList();
		BalanceDayResponse.Eaten eaten = eaten(counted);
		Integer burned = withBurned.isEmpty() ? null
				: CalorieCalculator.rounded(average(withBurned.stream().map(Day::burned).toList()));
		List<BigDecimal> targets = (counted.isEmpty() ? days : counted).stream().map(Day::target)
				.filter(Objects::nonNull).map(BigDecimal::valueOf).toList();
		BigDecimal kilos = weeks.getLast().kilos();
		LocalDate monday = days.getFirst().response().date();
		boolean inProgress = monday.equals(monday(today));
		return new BalanceWeekResponse(monday, days.getLast().response().date(), inProgress,
				counted.size(), withBurned.size(), eaten, burned,
				burned == null ? null : eaten(withBurned).kcal() - burned,
				targets.isEmpty() ? null : CalorieCalculator.rounded(average(targets)),
				days.stream().map(Day::target).distinct().count() > 1,
				kilos == null ? null : kilos.setScale(2, RoundingMode.HALF_UP),
				(int) days.stream().filter(day -> day.kilos() != null).count(),
				WeekResultCalculator.result(weeks, inProgress, goals),
				inProgress ? null : WeekResultCalculator.real(weeks));
	}

	/** The average; {@code null} without days. */
	private static BalanceDayResponse.Eaten eaten(List<Day> days) {
		return days.isEmpty() ? null : toResponse(NutrientCalculator.divide(
				days.stream().map(Day::eaten).reduce(NutrientCalculator.ZERO, NutrientCalculator::add), days.size()));
	}

	private static BigDecimal average(List<BigDecimal> values) {
		return values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
				.divide(BigDecimal.valueOf(values.size()), MathContext.DECIMAL128);
	}

	private static BalanceDayResponse.Eaten toResponse(Nutrients nutrients) {
		Nutrients rounded = NutrientCalculator.rounded(nutrients);
		return new BalanceDayResponse.Eaten(CalorieCalculator.rounded(nutrients.kcal()), rounded.proteinGrams(),
				rounded.carbsGrams(), rounded.fatGrams());
	}
}
