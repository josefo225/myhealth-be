package com.shk.myhealth.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.StrengthOrderRequest;
import com.shk.myhealth.dto.request.StrengthSessionExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthSetsRequest;
import com.shk.myhealth.dto.response.StrengthExerciseResponse;
import com.shk.myhealth.dto.response.StrengthHistoryResponse;
import com.shk.myhealth.dto.response.StrengthSessionResponse;
import com.shk.myhealth.dto.response.StrengthSessionResponse.LastTime;
import com.shk.myhealth.dto.response.StrengthSessionResponse.SessionExercise;
import com.shk.myhealth.dto.response.StrengthSessionSummaryResponse;
import com.shk.myhealth.entity.OwnStrengthExercise;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.entity.StrengthSession;
import com.shk.myhealth.entity.StrengthSessionExercise;
import com.shk.myhealth.entity.StrengthSet;
import com.shk.myhealth.entity.StrengthType;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.repository.OwnStrengthExerciseRepository;
import com.shk.myhealth.repository.StrengthSessionExerciseRepository;
import com.shk.myhealth.repository.StrengthSessionRepository;

/**
 * The strength sessions of the current user, one per day. They are used in the gym with a bad connection, so repeating
 * a request is always harmless. Every change locks the session first, so two at once are saved one after the other.
 */
@Service
@Transactional(readOnly = true)
public class StrengthSessionService {

	private static final Logger log = LoggerFactory.getLogger(StrengthSessionService.class);

	private final StrengthSessionRepository sessionRepository;
	private final StrengthSessionExerciseRepository exerciseRepository;
	private final OwnStrengthExerciseRepository ownRepository;
	private final CurrentUser currentUser;

	public StrengthSessionService(StrengthSessionRepository sessionRepository,
			StrengthSessionExerciseRepository exerciseRepository, OwnStrengthExerciseRepository ownRepository,
			CurrentUser currentUser) {
		this.sessionRepository = sessionRepository;
		this.exerciseRepository = exerciseRepository;
		this.ownRepository = ownRepository;
		this.currentUser = currentUser;
	}

	/** Always newest first, also the ones without done sets. */
	public Page<StrengthSessionSummaryResponse> list(Pageable pageable) {
		Page<StrengthSession> sessions = sessionRepository.findByUserIdOrderByDateDesc(currentUser.id(),
				PageRequest.of(pageable.getPageNumber(), pageable.getPageSize()));
		Map<Long, List<StrengthSessionExercise>> exercises = exerciseRepository
				.findBySessionIdInOrderByPosition(sessions.map(StrengthSession::getId).toList()).stream()
				.collect(Collectors.groupingBy(exercise -> exercise.getSession().getId()));
		return sessions.map(session -> summary(session, exercises.getOrDefault(session.getId(), List.of())));
	}

	public StrengthSessionResponse get(LocalDate date) {
		// The session goes first: if something changes meanwhile, its version is the old one and never a newer one.
		StrengthSession session = sessionRepository.findByUserIdAndDate(currentUser.id(), date)
				.orElseThrow(() -> notFound(date));
		List<StrengthSessionExercise> exercises = exerciseRepository
				.findBySessionIdInOrderByPosition(List.of(session.getId()));
		Map<Object, StrengthSessionExercise> last = exerciseRepository
				.findByIdIn(exerciseRepository.findLastTimes(session.getId())).stream()
				.collect(Collectors.toMap(StrengthSessionService::key, Function.identity()));
		return new StrengthSessionResponse(date, volume(exercises),
				exercises.stream().map(exercise -> toResponse(exercise, last.get(key(exercise)))).toList(),
				session.getVersion());
	}

	/** Exactly one of the two exercises. A hidden own one too: what was done is still there. */
	public StrengthHistoryResponse history(StrengthExercise exercise, Long ownExerciseId, LocalDate from) {
		checkFixedOrOwn(exercise, ownExerciseId);
		StrengthExerciseResponse response = exercise != null ? new StrengthExerciseResponse(exercise)
				: new StrengthExerciseResponse(ownRepository.findByIdAndUserId(ownExerciseId, currentUser.id())
						.orElseThrow(() -> new ResourceNotFoundException("StrengthExercise", ownExerciseId)));
		return new StrengthHistoryResponse(response,
				exerciseRepository.findHistory(currentUser.id(), exercise, ownExerciseId, from).stream()
						.filter(done -> !doneSets(done).isEmpty())
						.map(done -> new StrengthHistoryResponse.Session(done.getSession().getDate(), doneSets(done),
								StrengthCalculator.best(done.getSets()),
								StrengthCalculator.volume(response.type(), done.getSets())))
						.toList());
	}

	/**
	 * Creates the session of a day, empty or with the exercises and sets of another one, which start as not done. When
	 * the day already has a session, nothing changes.
	 *
	 * @param copyFrom the day of the session to copy, or {@code null}
	 * @return whether it was created now
	 */
	@Transactional
	public boolean create(LocalDate date, LocalDate copyFrom) {
		DateRules.check("strengthSession", date);
		if (sessionRepository.existsByUserIdAndDate(currentUser.id(), date)) {
			return false;
		}
		List<StrengthSessionExercise> source = copyFrom == null ? List.of()
				: exerciseRepository.findBySessionIdInOrderByPosition(
						List.of(sessionRepository.findByUserIdAndDate(currentUser.id(), copyFrom)
								.orElseThrow(() -> notFound(copyFrom)).getId()));
		if (sessionRepository.createIfMissing(currentUser.id(), date) == 0) {
			return false;
		}
		StrengthSession session = find(date);
		exerciseRepository.saveAll(source.stream().map(exercise -> copy(exercise, session)).toList());
		log.info("Strength session created: id={}", session.getId());
		return true;
	}

	/** @param version the one that the client loaded; any change since then is a conflict, also in the sets */
	@Transactional
	public void delete(LocalDate date, long version) {
		StrengthSession session = find(date);
		if (session.getVersion() != version) {
			throw new ObjectOptimisticLockingFailureException(StrengthSession.class, date);
		}
		exerciseRepository.deleteOfSession(session.getId());
		sessionRepository.delete(session);
		log.info("Strength session deleted: id={}", session.getId());
	}

	/**
	 * Adds an exercise at the end, without sets. When the session already has it, nothing changes.
	 *
	 * @return whether it was added now
	 */
	@Transactional
	public boolean addExercise(LocalDate date, StrengthSessionExerciseCreateRequest request) {
		checkFixedOrOwn(request.exercise(), request.ownExerciseId());
		StrengthSession session = find(date);
		List<StrengthSessionExercise> exercises = exercises(session);
		Object key = request.exercise() != null ? request.exercise() : request.ownExerciseId();
		if (exercises.stream().anyMatch(exercise -> key(exercise).equals(key))) {
			return false;
		}
		if (exercises.size() >= Limits.MAX_SESSION_EXERCISES) {
			throw new BusinessRuleException("strengthSession.tooManyExercises", "The session has too many exercises",
					Map.of("max", Limits.MAX_SESSION_EXERCISES));
		}
		StrengthSessionExercise exercise = new StrengthSessionExercise();
		exercise.setSession(session);
		exercise.setExercise(request.exercise());
		exercise.setOwnExercise(request.ownExerciseId() == null ? null : ownExercise(request.ownExerciseId()));
		exercise.setPosition(exercises.isEmpty() ? 0 : exercises.getLast().getPosition() + 1);
		session.touch();
		log.info("Strength session exercise added: id={}", exerciseRepository.save(exercise).getId());
		return true;
	}

	/** Replaces the sets of one exercise. Repeating the last request changes nothing, also with its old version. */
	@Transactional
	public void saveSets(LocalDate date, Long id, StrengthSetsRequest request) {
		StrengthSession session = find(date);
		StrengthSessionExercise exercise = findExercise(session, id);
		checkValues(exercise.getType(), request.sets());
		List<StrengthSet> sets = request.sets().stream().map(StrengthSet::normalized).toList();
		if (sets.equals(List.copyOf(exercise.getSets()))) {
			return;
		}
		checkVersion(exercise, request.version());
		// Changes the same list, so only the sets that are different are saved.
		for (int i = 0; i < sets.size(); i++) {
			if (i == exercise.getSets().size()) {
				exercise.getSets().add(sets.get(i));
			} else if (!sets.get(i).equals(exercise.getSets().get(i))) {
				exercise.getSets().set(i, sets.get(i));
			}
		}
		exercise.getSets().subList(sets.size(), exercise.getSets().size()).clear();
		session.touch();
		log.info("Strength sets saved: sessionExerciseId={}", id);
	}

	/** Never changes the sets or the versions of the exercises. The last order wins. */
	@Transactional
	public void changeOrder(LocalDate date, StrengthOrderRequest request) {
		StrengthSession session = find(date);
		Map<Long, StrengthSessionExercise> exercises = exercises(session).stream()
				.collect(Collectors.toMap(StrengthSessionExercise::getId, Function.identity()));
		// Some exercise was added or removed meanwhile, in another place.
		if (request.exerciseIds().size() != exercises.size()
				|| !exercises.keySet().equals(new HashSet<>(request.exerciseIds()))) {
			throw new ObjectOptimisticLockingFailureException(StrengthSession.class, date);
		}
		for (int i = 0; i < exercises.size(); i++) {
			exercises.get(request.exerciseIds().get(i)).setPosition(i);
		}
		session.touch();
		log.info("Strength session order changed: id={}", session.getId());
	}

	/** With its sets. */
	@Transactional
	public void deleteExercise(LocalDate date, Long id, long version) {
		StrengthSession session = find(date);
		StrengthSessionExercise exercise = findExercise(session, id);
		checkVersion(exercise, version);
		exerciseRepository.delete(exercise);
		session.touch();
		log.info("Strength session exercise deleted: id={}", id);
	}

	/** To change it: another change of the same session waits until this one ends. */
	private StrengthSession find(LocalDate date) {
		return sessionRepository.findWithLockByUserIdAndDate(currentUser.id(), date)
				.orElseThrow(() -> notFound(date));
	}

	private static ResourceNotFoundException notFound(LocalDate date) {
		return new ResourceNotFoundException("StrengthSession", date);
	}

	private List<StrengthSessionExercise> exercises(StrengthSession session) {
		return exerciseRepository.findBySessionIdInOrderByPosition(List.of(session.getId()));
	}

	private StrengthSessionExercise findExercise(StrengthSession session, Long id) {
		return exerciseRepository.findByIdAndSessionId(id, session.getId())
				.orElseThrow(() -> new ResourceNotFoundException("StrengthSessionExercise", id));
	}

	private static void checkVersion(StrengthSessionExercise exercise, long version) {
		if (exercise.getVersion() != version) {
			throw new ObjectOptimisticLockingFailureException(StrengthSessionExercise.class, exercise.getId());
		}
	}

	private OwnStrengthExercise ownExercise(Long id) {
		OwnStrengthExercise own = ownRepository.findByIdAndUserId(id, currentUser.id())
				.orElseThrow(() -> new BusinessRuleException("strengthExercise.unknown",
						"The strength exercise doesn't exist", Map.of("ownExerciseId", id)));
		if (!own.isActive()) {
			throw new BusinessRuleException("strengthSession.exerciseHidden", "A hidden exercise can't be added",
					Map.of("ownExerciseId", id, "name", own.getName()));
		}
		return own;
	}

	private static void checkFixedOrOwn(StrengthExercise exercise, Long ownExerciseId) {
		if ((exercise == null) == (ownExerciseId == null)) {
			throw new BusinessRuleException("strengthSession.fixedOrOwn", "Send a fixed exercise or an own one, not both",
					Map.of());
		}
	}

	private static void checkValues(StrengthType type, List<StrengthSet> sets) {
		for (int i = 0; i < sets.size(); i++) {
			StrengthSet set = sets.get(i);
			if ((set.kilos() != null) != (type == StrengthType.WEIGHT)
					|| (set.repetitions() != null) != (type != StrengthType.TIME)
					|| (set.seconds() != null) != (type == StrengthType.TIME)) {
				throw new BusinessRuleException("strengthSession.setValues",
						"The values of the set aren't the ones of its type of exercise", Map.of("set", i, "type", type));
			}
		}
	}

	private static StrengthSessionExercise copy(StrengthSessionExercise source, StrengthSession session) {
		StrengthSessionExercise exercise = new StrengthSessionExercise();
		exercise.setSession(session);
		exercise.setExercise(source.getExercise());
		exercise.setOwnExercise(source.getOwnExercise());
		exercise.setPosition(source.getPosition());
		exercise.getSets().addAll(source.getSets().stream().map(StrengthSet::notDone).toList());
		return exercise;
	}

	/** What makes two exercises the same one, in any session: the code of a fixed one, or the id of an own one. */
	private static Object key(StrengthSessionExercise exercise) {
		return exercise.getExercise() != null ? exercise.getExercise() : exercise.getOwnExercise().getId();
	}

	private static List<StrengthSet> doneSets(StrengthSessionExercise exercise) {
		return exercise.getSets().stream().filter(StrengthSet::done).toList();
	}

	private static BigDecimal volume(List<StrengthSessionExercise> exercises) {
		return exercises.stream().map(exercise -> StrengthCalculator.volume(exercise.getType(), exercise.getSets()))
				.filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static StrengthSessionSummaryResponse summary(StrengthSession session,
			List<StrengthSessionExercise> exercises) {
		return new StrengthSessionSummaryResponse(session.getDate(),
				exercises.stream().map(StrengthSessionService::exerciseResponse).toList(),
				exercises.stream().mapToInt(exercise -> doneSets(exercise).size()).sum(), volume(exercises));
	}

	/** @param last the same exercise the last time it was done, or {@code null} */
	private static SessionExercise toResponse(StrengthSessionExercise exercise, StrengthSessionExercise last) {
		return new SessionExercise(exercise.getId(), exerciseResponse(exercise), List.copyOf(exercise.getSets()),
				StrengthCalculator.volume(exercise.getType(), exercise.getSets()),
				StrengthCalculator.best(exercise.getSets()),
				last == null ? null : new LastTime(last.getSession().getDate(), doneSets(last)), exercise.getVersion());
	}

	private static StrengthExerciseResponse exerciseResponse(StrengthSessionExercise exercise) {
		return exercise.getExercise() != null ? new StrengthExerciseResponse(exercise.getExercise())
				: new StrengthExerciseResponse(exercise.getOwnExercise());
	}
}
