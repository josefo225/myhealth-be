package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.config.Limits;
import com.shk.myhealth.dto.request.StrengthExerciseActiveRequest;
import com.shk.myhealth.dto.request.StrengthExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthExerciseUpdateRequest;
import com.shk.myhealth.dto.response.OwnStrengthExerciseResponse;
import com.shk.myhealth.dto.response.StrengthExerciseListResponse;
import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.OwnStrengthExercise;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.entity.StrengthType;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.StrengthExerciseMapper;
import com.shk.myhealth.repository.OwnStrengthExerciseRepository;
import com.shk.myhealth.repository.StrengthLastUse;
import com.shk.myhealth.repository.StrengthSessionExerciseRepository;

@ExtendWith(MockitoExtension.class)
class StrengthExerciseServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final StrengthExerciseCreateRequest NEW = new StrengthExerciseCreateRequest("Hang",
			MuscleGroup.BACK, StrengthType.TIME);

	@Mock
	private OwnStrengthExerciseRepository repository;
	@Mock
	private StrengthSessionExerciseRepository sessionExerciseRepository;
	@Spy
	private StrengthExerciseMapper mapper = Mappers.getMapper(StrengthExerciseMapper.class);
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private StrengthExerciseService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
		lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void theListHasTheFixedOnesAndTheOwnOnes() {
		when(repository.findByUserIdOrderByName(USER_ID)).thenReturn(List.of(exercise(7L, "Hang", false)));
		List<StrengthLastUse> uses = List.of(use(StrengthExercise.PLANK, null, 5), use(null, 7L, 6));
		when(sessionExerciseRepository.findLastUses(USER_ID)).thenReturn(uses);

		StrengthExerciseListResponse list = service.list();

		assertThat(list.fixed()).hasSize(50).contains(
				new StrengthExerciseListResponse.Fixed(StrengthExercise.PLANK, MuscleGroup.CORE, StrengthType.TIME,
						LocalDate.of(2026, 1, 5)),
				new StrengthExerciseListResponse.Fixed(StrengthExercise.DIP, null));
		assertThat(list.own()).containsExactly(new StrengthExerciseListResponse.Own(7L, "Hang", MuscleGroup.BACK,
				StrengthType.TIME, false, 2, LocalDate.of(2026, 1, 6)));
	}

	@Test
	void createBelongsToTheUser() {
		OwnStrengthExerciseResponse response = service.create(NEW);

		assertThat(response.name()).isEqualTo("Hang");
		assertThat(response.active()).isTrue();
		verify(repository).save(argThat(saved -> saved.getUserId().equals(USER_ID)));
	}

	@Test
	void aRepeatedNameIsRejectedAlsoWhenItIsHidden() {
		when(repository.findSameName(USER_ID, "Hang")).thenReturn(List.of(exercise(7L, "hang", false)));

		assertThatThrownBy(() -> service.create(NEW)).isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly("strengthExercise.nameTaken",
						Map.of("id", 7L, "name", "hang", "active", false));
		verify(repository, never()).save(any());
	}

	@Test
	void theOwnOnesHaveALimit() {
		when(repository.countByUserId(USER_ID)).thenReturn(Limits.MAX_OWN_STRENGTH_EXERCISES - 1L);
		service.create(NEW);

		when(repository.countByUserId(USER_ID)).thenReturn((long) Limits.MAX_OWN_STRENGTH_EXERCISES);
		assertThatThrownBy(() -> service.create(NEW)).extracting("code", "args")
				.containsExactly("strengthExercise.tooMany", Map.of("max", 200));
	}

	@Test
	void updateKeepsItsOwnName() {
		OwnStrengthExercise exercise = exercise(7L, "hang", true);
		when(repository.findByIdAndUserId(7L, USER_ID)).thenReturn(Optional.of(exercise));
		when(repository.findSameName(USER_ID, "Hang")).thenReturn(List.of(exercise));

		assertThat(service.update(7L, update(2)).name()).isEqualTo("Hang");

		when(repository.findSameName(USER_ID, "Hang")).thenReturn(List.of(exercise, exercise(8L, "HANG", true)));
		assertThatThrownBy(() -> service.update(7L, update(2))).extracting("code")
				.isEqualTo("strengthExercise.nameTaken");
	}

	@Test
	void theTypeCantChangeOnceASessionHasTheExercise() {
		when(repository.findByIdAndUserId(7L, USER_ID)).thenReturn(Optional.of(exercise(7L, "Hang", true)));
		when(sessionExerciseRepository.existsByOwnExerciseId(7L)).thenReturn(true);
		StrengthExerciseUpdateRequest otherType = new StrengthExerciseUpdateRequest("Hang", MuscleGroup.BACK,
				StrengthType.WEIGHT, 2L);

		assertThatThrownBy(() -> service.update(7L, otherType)).extracting("code", "args")
				.containsExactly("strengthExercise.typeInUse", Map.of("type", StrengthType.TIME));
		verify(repository, never()).saveAndFlush(any());
		// The name and the group still can.
		service.update(7L, new StrengthExerciseUpdateRequest("Dead hang", MuscleGroup.ARMS, StrengthType.TIME, 2L));

		when(sessionExerciseRepository.existsByOwnExerciseId(7L)).thenReturn(false);
		assertThat(service.update(7L, otherType).type()).isEqualTo(StrengthType.WEIGHT);
	}

	@Test
	void hideAndShow() {
		when(repository.findByIdAndUserId(7L, USER_ID)).thenReturn(Optional.of(exercise(7L, "Hang", true)));

		assertThat(service.changeActive(7L, new StrengthExerciseActiveRequest(false, 2L)).active()).isFalse();
		assertThat(service.changeActive(7L, new StrengthExerciseActiveRequest(true, 2L)).active()).isTrue();
	}

	@Test
	void anOldVersionIsAConflict() {
		when(repository.findByIdAndUserId(7L, USER_ID)).thenReturn(Optional.of(exercise(7L, "Hang", true)));

		assertThatThrownBy(() -> service.update(7L, update(1)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		assertThatThrownBy(() -> service.changeActive(7L, new StrengthExerciseActiveRequest(false, 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void anotherUsersIsNotFound() {
		when(repository.findByIdAndUserId(9L, USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.update(9L, update(0))).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code").isEqualTo("strengthExercise.notFound");
	}

	private static StrengthLastUse use(StrengthExercise exercise, Long ownExerciseId, int day) {
		StrengthLastUse use = mock(StrengthLastUse.class);
		lenient().when(use.getExercise()).thenReturn(exercise);
		lenient().when(use.getOwnExerciseId()).thenReturn(ownExerciseId);
		lenient().when(use.getDate()).thenReturn(LocalDate.of(2026, 1, day));
		return use;
	}

	private static StrengthExerciseUpdateRequest update(long version) {
		return new StrengthExerciseUpdateRequest("Hang", MuscleGroup.BACK, StrengthType.TIME, version);
	}

	private static OwnStrengthExercise exercise(Long id, String name, boolean active) {
		OwnStrengthExercise exercise = new OwnStrengthExercise();
		exercise.setId(id);
		exercise.setName(name);
		exercise.setMuscleGroup(MuscleGroup.BACK);
		exercise.setType(StrengthType.TIME);
		exercise.setActive(active);
		exercise.setVersion(2);
		return exercise;
	}
}
