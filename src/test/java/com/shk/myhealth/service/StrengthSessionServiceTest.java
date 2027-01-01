package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.StrengthOrderRequest;
import com.shk.myhealth.dto.request.StrengthSessionExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthSetsRequest;
import com.shk.myhealth.dto.response.StrengthHistoryResponse;
import com.shk.myhealth.dto.response.StrengthSessionResponse;
import com.shk.myhealth.dto.response.StrengthSessionSummaryResponse;
import com.shk.myhealth.entity.MuscleGroup;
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

@ExtendWith(MockitoExtension.class)
class StrengthSessionServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final LocalDate BEFORE = LocalDate.of(2025, 12, 29);

	@Mock
	private StrengthSessionRepository sessionRepository;
	@Mock
	private StrengthSessionExerciseRepository exerciseRepository;
	@Mock
	private OwnStrengthExerciseRepository ownRepository;
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private StrengthSessionService service;
	@Captor
	private ArgumentCaptor<List<StrengthSessionExercise>> saved;

	private final StrengthSession session = session(1L, DATE);
	private final StrengthSession before = session(2L, BEFORE);

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(sessionRepository.findByUserIdAndDate(USER_ID, DATE)).thenReturn(Optional.of(session));
		lenient().when(sessionRepository.findByUserIdAndDate(USER_ID, BEFORE)).thenReturn(Optional.of(before));
		lenient().when(sessionRepository.findWithLockByUserIdAndDate(USER_ID, DATE)).thenReturn(Optional.of(session));
		lenient().when(exerciseRepository.save(any())).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void theSessionHasItsNumbersAndTheLastTime() {
		StrengthSessionExercise bench = exercise(10L, session, StrengthExercise.BENCH_PRESS, weight("60", 8, true));
		StrengthSessionExercise hang = exercise(11L, session, own(7L, true));
		StrengthSessionExercise lastHang = exercise(5L, before, own(7L, true), seconds(30, true), seconds(40, false));
		contains(session, bench, hang);
		when(exerciseRepository.findLastTimes(1L)).thenReturn(List.of(5L));
		when(exerciseRepository.findByIdIn(List.of(5L))).thenReturn(List.of(lastHang));

		StrengthSessionResponse response = service.get(DATE);

		assertThat(response.volume()).isEqualByComparingTo("480");
		assertThat(response.exercises()).extracting(StrengthSessionResponse.SessionExercise::id)
				.containsExactly(10L, 11L);
		assertThat(response.exercises().getFirst().best()).isEqualTo(weight("60", 8, true));
		assertThat(response.exercises().getFirst().last()).isNull();
		assertThat(response.exercises().getLast().exercise().name()).isEqualTo("Hang");
		assertThat(response.exercises().getLast().volume()).isNull();
		assertThat(response.exercises().getLast().last())
				.isEqualTo(new StrengthSessionResponse.LastTime(BEFORE, List.of(seconds(30, true))));
	}

	@Test
	void theListIsAlwaysNewestFirst() {
		when(sessionRepository.findByUserIdOrderByDateDesc(USER_ID, PageRequest.of(1, 5)))
				.thenReturn(new PageImpl<>(List.of(session, before)));
		when(exerciseRepository.findBySessionIdInOrderByPosition(List.of(1L, 2L))).thenReturn(List.of(
				exercise(10L, session, StrengthExercise.BENCH_PRESS, weight("60", 8, true), weight("60", 8, false))));

		List<StrengthSessionSummaryResponse> list = service.list(PageRequest.of(1, 5, Sort.by("other"))).getContent();

		assertThat(list.getFirst().doneSets()).isEqualTo(1);
		assertThat(list.getFirst().volume()).isEqualByComparingTo("480");
		assertThat(list.getLast()).isEqualTo(new StrengthSessionSummaryResponse(BEFORE, List.of(), 0, BigDecimal.ZERO));
	}

	@Test
	void theHistoryOnlyHasSessionsWithDoneSets() {
		when(ownRepository.findByIdAndUserId(7L, USER_ID)).thenReturn(Optional.of(own(7L, false)));
		when(exerciseRepository.findHistory(USER_ID, null, 7L, BEFORE)).thenReturn(List.of(
				exercise(11L, session, own(7L, false), seconds(30, false)),
				exercise(5L, before, own(7L, false), seconds(30, true), seconds(40, false))));

		StrengthHistoryResponse history = service.history(null, 7L, BEFORE);

		assertThat(history.exercise().active()).isFalse();
		assertThat(history.sessions()).containsExactly(
				new StrengthHistoryResponse.Session(BEFORE, List.of(seconds(30, true)), seconds(30, true), null));
	}

	@Test
	void theHistoryIsOfOneExerciseOfTheUser() {
		assertThatThrownBy(() -> service.history(null, null, DATE)).extracting("code")
				.isEqualTo("strengthSession.fixedOrOwn");
		assertThatThrownBy(() -> service.history(null, 9L, DATE)).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code").isEqualTo("strengthExercise.notFound");
	}

	@Test
	void creatingItAgainChangesNothing() {
		when(sessionRepository.existsByUserIdAndDate(USER_ID, DATE)).thenReturn(true);

		assertThat(service.create(DATE, BEFORE)).isFalse();

		// Another request created it after the check.
		when(sessionRepository.existsByUserIdAndDate(USER_ID, DATE)).thenReturn(false);
		assertThat(service.create(DATE, null)).isFalse();
		verify(exerciseRepository, never()).saveAll(any());
	}

	@Test
	void theCopyStartsAsNotDoneAlsoWithAHiddenExercise() {
		when(sessionRepository.createIfMissing(USER_ID, DATE)).thenReturn(1);
		contains(before, exercise(5L, before, StrengthExercise.BENCH_PRESS, weight("60", 8, true)),
				exercise(6L, before, own(7L, false), seconds(30, true)));

		assertThat(service.create(DATE, BEFORE)).isTrue();

		verify(exerciseRepository).saveAll(saved.capture());
		assertThat(saved.getValue()).allMatch(exercise -> exercise.getSession() == session && exercise.getId() == null);
		assertThat(saved.getValue()).flatExtracting(StrengthSessionExercise::getSets)
				.containsExactly(weight("60", 8, false), seconds(30, false));
		assertThat(saved.getValue().getLast().getOwnExercise().getId()).isEqualTo(7L);
	}

	@Test
	void aWrongDayIsRejected() {
		LocalDate future = LocalDate.now().plusDays(3);
		LocalDate missing = LocalDate.of(2025, 1, 1);

		assertThatThrownBy(() -> service.create(future, null)).extracting("code")
				.isEqualTo("strengthSession.futureDate");
		assertThatThrownBy(() -> service.create(DATE, missing)).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code").isEqualTo("strengthSession.notFound");
		verify(sessionRepository, never()).createIfMissing(any(), any());
	}

	@Test
	void deleteChecksTheVersion() {
		assertThatThrownBy(() -> service.delete(DATE, 2)).isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(sessionRepository, never()).delete(any());

		service.delete(DATE, 3);

		verify(exerciseRepository).deleteOfSession(1L);
		verify(sessionRepository).delete(session);
	}

	@Test
	void anExerciseIsAddedAtTheEndAndOnlyOnce() {
		StrengthSessionExercise bench = exercise(10L, session, StrengthExercise.BENCH_PRESS);
		bench.setPosition(4);
		contains(session, bench);
		when(ownRepository.findByIdAndUserId(7L, USER_ID)).thenReturn(Optional.of(own(7L, true)));
		ArgumentCaptor<StrengthSessionExercise> added = ArgumentCaptor.forClass(StrengthSessionExercise.class);

		assertThat(service.addExercise(DATE, add(StrengthExercise.BENCH_PRESS, null))).isFalse();
		assertThat(session.getUpdatedAt()).isNull();
		assertThat(service.addExercise(DATE, add(null, 7L))).isTrue();

		verify(exerciseRepository).save(added.capture());
		assertThat(added.getValue().getPosition()).isEqualTo(5);
		assertThat(session.getUpdatedAt()).isNotNull();
	}

	@Test
	void anExerciseThatCantBeAdded() {
		when(ownRepository.findByIdAndUserId(7L, USER_ID)).thenReturn(Optional.of(own(7L, false)));

		assertThatThrownBy(() -> service.addExercise(DATE, add(StrengthExercise.DIP, 7L))).extracting("code")
				.isEqualTo("strengthSession.fixedOrOwn");
		assertThatThrownBy(() -> service.addExercise(DATE, add(null, 7L))).extracting("code", "args")
				.containsExactly("strengthSession.exerciseHidden", Map.of("ownExerciseId", 7L, "name", "Hang"));
		assertThatThrownBy(() -> service.addExercise(DATE, add(null, 9L))).extracting("code")
				.isEqualTo("strengthExercise.unknown");

		contains(session, Stream.of(StrengthExercise.values()).limit(30)
				.map(code -> exercise(1L, session, code)).toArray(StrengthSessionExercise[]::new));
		assertThatThrownBy(() -> service.addExercise(DATE, add(StrengthExercise.PLANK, null))).extracting("code")
				.isEqualTo("strengthSession.tooManyExercises");
		verify(exerciseRepository, never()).save(any());
	}

	@Test
	void theSetsAreReplaced() {
		StrengthSessionExercise bench = exercise(10L, session, StrengthExercise.BENCH_PRESS, weight("40", 10, true),
				weight("60", 8, true), weight("60", 7, false));
		when(exerciseRepository.findByIdAndSessionId(10L, 1L)).thenReturn(Optional.of(bench));

		service.saveSets(DATE, 10L, sets(3, weight("40", 10, true), weight("60", 9, true)));
		assertThat(bench.getSets()).containsExactly(weight("40.00", 10, true), weight("60.00", 9, true));

		service.saveSets(DATE, 10L, sets(3, weight("40", 10, true), weight("60", 9, true), weight("60", 9, false)));
		assertThat(bench.getSets()).hasSize(3);
		assertThat(session.getUpdatedAt()).isNotNull();
	}

	@Test
	void repeatingTheSameSetsIsHarmlessAlsoWithTheOldVersion() {
		StrengthSessionExercise bench = exercise(10L, session, StrengthExercise.BENCH_PRESS, weight("60.00", 8, true));
		when(exerciseRepository.findByIdAndSessionId(10L, 1L)).thenReturn(Optional.of(bench));

		service.saveSets(DATE, 10L, sets(2, weight("60", 8, true)));
		assertThat(session.getUpdatedAt()).isNull();

		assertThatThrownBy(() -> service.saveSets(DATE, 10L, sets(2, weight("60", 9, true))))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		assertThat(bench.getSets()).containsExactly(weight("60.00", 8, true));
	}

	@Test
	void theValuesOfASetAreTheOnesOfItsType() {
		when(exerciseRepository.findByIdAndSessionId(10L, 1L))
				.thenReturn(Optional.of(exercise(10L, session, StrengthExercise.BENCH_PRESS)));
		when(exerciseRepository.findByIdAndSessionId(11L, 1L))
				.thenReturn(Optional.of(exercise(11L, session, StrengthExercise.PUSH_UP)));
		StrengthSet repetitions = new StrengthSet(null, 8, null, false, true);

		assertThatThrownBy(() -> service.saveSets(DATE, 10L, sets(3, weight("60", 8, true), repetitions)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("strengthSession.setValues", Map.of("set", 1, "type", StrengthType.WEIGHT));
		for (StrengthSet set : List.of(weight("10", 8, true), seconds(8, true),
				new StrengthSet(null, 8, 8, false, true))) {
			assertThatThrownBy(() -> service.saveSets(DATE, 11L, sets(3, set))).extracting("code")
					.isEqualTo("strengthSession.setValues");
		}
		service.saveSets(DATE, 11L, sets(3, repetitions));
	}

	@Test
	void theOrderNeedsAllTheExercises() {
		StrengthSessionExercise bench = exercise(10L, session, StrengthExercise.BENCH_PRESS);
		StrengthSessionExercise dip = exercise(11L, session, StrengthExercise.DIP);
		contains(session, bench, dip);

		for (List<Long> wrong : List.of(List.of(10L), List.of(10L, 10L), List.of(10L, 11L, 11L), List.of(10L, 12L))) {
			assertThatThrownBy(() -> service.changeOrder(DATE, new StrengthOrderRequest(wrong)))
					.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		}
		service.changeOrder(DATE, new StrengthOrderRequest(List.of(11L, 10L)));

		assertThat(dip.getPosition()).isZero();
		assertThat(bench.getPosition()).isEqualTo(1);
	}

	@Test
	void anExerciseIsRemovedWithItsVersion() {
		StrengthSessionExercise bench = exercise(10L, session, StrengthExercise.BENCH_PRESS);
		when(exerciseRepository.findByIdAndSessionId(10L, 1L)).thenReturn(Optional.of(bench));

		assertThatThrownBy(() -> service.deleteExercise(DATE, 10L, 2))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(exerciseRepository, never()).delete(any());

		service.deleteExercise(DATE, 10L, 3);
		verify(exerciseRepository).delete(bench);

		assertThatThrownBy(() -> service.deleteExercise(DATE, 12L, 3)).extracting("code")
				.isEqualTo("strengthSessionExercise.notFound");
	}

	private void contains(StrengthSession owner, StrengthSessionExercise... exercises) {
		when(exerciseRepository.findBySessionIdInOrderByPosition(List.of(owner.getId())))
				.thenReturn(List.of(exercises));
	}

	private static StrengthSessionExerciseCreateRequest add(StrengthExercise exercise, Long ownExerciseId) {
		return new StrengthSessionExerciseCreateRequest(exercise, ownExerciseId);
	}

	private static StrengthSetsRequest sets(long version, StrengthSet... sets) {
		return new StrengthSetsRequest(List.of(sets), version);
	}

	private static StrengthSet weight(String kilos, int repetitions, boolean done) {
		return new StrengthSet(new BigDecimal(kilos), repetitions, null, false, done);
	}

	private static StrengthSet seconds(int seconds, boolean done) {
		return new StrengthSet(null, null, seconds, false, done);
	}

	private static StrengthSession session(Long id, LocalDate date) {
		StrengthSession session = new StrengthSession();
		session.setId(id);
		session.setDate(date);
		session.setVersion(3);
		return session;
	}

	private static StrengthSessionExercise exercise(Long id, StrengthSession session, Object code, StrengthSet... sets) {
		StrengthSessionExercise exercise = new StrengthSessionExercise();
		exercise.setId(id);
		exercise.setSession(session);
		if (code instanceof OwnStrengthExercise own) {
			exercise.setOwnExercise(own);
		} else {
			exercise.setExercise((StrengthExercise) code);
		}
		exercise.getSets().addAll(List.of(sets));
		exercise.setVersion(3);
		return exercise;
	}

	private static OwnStrengthExercise own(Long id, boolean active) {
		OwnStrengthExercise own = new OwnStrengthExercise();
		own.setId(id);
		own.setName("Hang");
		own.setMuscleGroup(MuscleGroup.BACK);
		own.setType(StrengthType.TIME);
		own.setActive(active);
		return own;
	}
}
