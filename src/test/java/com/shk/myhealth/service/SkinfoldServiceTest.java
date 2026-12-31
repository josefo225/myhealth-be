package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.SkinfoldCreateRequest;
import com.shk.myhealth.dto.request.SkinfoldUpdateRequest;
import com.shk.myhealth.dto.response.SkinfoldResponse;
import com.shk.myhealth.dto.response.SkinfoldResult;
import com.shk.myhealth.entity.Folds;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.Skinfold;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.SkinfoldMapper;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.SkinfoldRepository;
import com.shk.myhealth.repository.SkinfoldWeight;

@ExtendWith(MockitoExtension.class)
class SkinfoldServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final Pageable PAGE = PageRequest.of(0, 20);
	private static final BigDecimal FOLD = new BigDecimal("20");
	/** The 3 folds of a man. */
	private static final Folds FOLDS = new Folds(FOLD, null, null, null, FOLD, null, FOLD);

	private final Profile profile = new Profile();


	@Mock
	private SkinfoldRepository repository;
	@Mock
	private ProfileRepository profileRepository;
	@Spy
	private SkinfoldMapper mapper = Mappers.getMapper(SkinfoldMapper.class);
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private SkinfoldService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(repository.save(any())).thenAnswer(call -> withId(call.getArgument(0)));
		lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
		profile.setSex(Sex.MALE);
		profile.setBirthDate(DATE.minusYears(30));
		lenient().when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
	}

	@Test
	void listWithoutRowsIsEmpty() {
		when(repository.search(USER_ID, null, null, PAGE)).thenReturn(Page.empty());

		assertThat(service.list(null, null, PAGE)).isEmpty();
	}

	@Test
	void anUnknownOrAnotherUsersOneIsNotFound() {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(1L)).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code").isEqualTo("skinfold.notFound");
		assertThatThrownBy(() -> service.update(1L, new SkinfoldUpdateRequest(DATE, FOLDS, 0L)))
				.isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ResourceNotFoundException.class);
		verify(repository, never()).delete(any(Skinfold.class));
	}

	@Test
	void createSavesItForTheCurrentUser() {
		SkinfoldResponse response = service.create(new SkinfoldCreateRequest(DATE, FOLDS));

		assertThat(response.date()).isEqualTo(DATE);
		assertThat(response.folds()).isEqualTo(FOLDS);
		verify(repository).save(argThat(saved -> saved.getUserId() == USER_ID));
	}

	@Test
	void aWrongDateIsRejected() {
		LocalDate typo = LocalDate.of(1899, 12, 31);
		found(skinfold(0));

		assertThatThrownBy(() -> service.create(new SkinfoldCreateRequest(typo, FOLDS)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("skinfold.dateTooOld");
		assertThatThrownBy(() -> service.update(1L, new SkinfoldUpdateRequest(typo, FOLDS, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("skinfold.dateTooOld");
		nothingSaved();
	}

	@Test
	void aSecondOneOnTheSameDayIsRejected() {
		when(repository.existsByUserIdAndDate(USER_ID, DATE)).thenReturn(true);
		found(skinfold(0));
		when(repository.existsByUserIdAndDateAndIdNot(USER_ID, DATE, 1L)).thenReturn(true);

		assertThatThrownBy(() -> service.create(new SkinfoldCreateRequest(DATE, FOLDS)))
				.isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly("skinfold.dateTaken", Map.of("date", DATE));
		assertThatThrownBy(() -> service.update(1L, new SkinfoldUpdateRequest(DATE, FOLDS, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("skinfold.dateTaken");
		nothingSaved();
	}

	@Test
	void updateWithAnOldVersionIsAConflict() {
		found(skinfold(2));

		assertThatThrownBy(() -> service.update(1L, new SkinfoldUpdateRequest(DATE, FOLDS, 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		nothingSaved();
	}

	@Test
	void deleteRemovesIt() {
		Skinfold skinfold = found(skinfold(0));

		service.delete(1L);

		verify(repository).delete(skinfold);
	}

	@Test
	void listUsesTheWeightOfEachSessionWithOneQuery() {
		Skinfold withoutWeight = skinfold(0);
		withoutWeight.setId(2L);
		when(repository.search(USER_ID, DATE, DATE.plusDays(7), PAGE))
				.thenReturn(new PageImpl<>(List.of(skinfold(0), withoutWeight)));
		when(repository.findWeights(List.of(1L, 2L))).thenReturn(List.of(weight()));

		List<SkinfoldResponse> sessions = service.list(DATE, DATE.plusDays(7), PAGE).getContent();

		assertThat(sessions.get(0).weightKilos()).isEqualTo("80.50");
		assertThat(sessions.get(0).weightDate()).isEqualTo(DATE.minusDays(3));
		assertThat(sessions.get(0).results()).extracting(SkinfoldResult::fatKilos).containsExactly(new BigDecimal("14.4"));
		assertThat(sessions.get(1).weightKilos()).isNull();
		assertThat(sessions.get(1).weightDate()).isNull();
		assertThat(sessions.get(1).results()).extracting(SkinfoldResult::fatKilos).containsOnlyNulls();
	}

	@Test
	void updateChangesTheFolds() {
		Skinfold skinfold = found(skinfold(2));
		Folds all = new Folds(FOLD, FOLD, FOLD, FOLD, FOLD, FOLD, FOLD);

		SkinfoldResponse response = service.update(1L, new SkinfoldUpdateRequest(DATE.plusDays(1), all, 2L));

		assertThat(response.folds()).isEqualTo(all);
		assertThat(response.date()).isEqualTo(DATE.plusDays(1));
		assertThat(response.results()).hasSize(2);
		verify(repository).saveAndFlush(skinfold);
	}

	@Test
	void theProfileIsRequired() {
		when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.create(new SkinfoldCreateRequest(DATE, FOLDS)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("skinfold.profileMissing");
		nothingSaved();
	}

	@Test
	void allTheFoldsOfAMethodAreRequired() {
		Folds two = new Folds(FOLD, null, null, null, FOLD, null, null);
		found(skinfold(0));

		assertThatThrownBy(() -> service.create(new SkinfoldCreateRequest(DATE, two)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("skinfold.foldsMissing");
		assertThatThrownBy(() -> service.update(1L, new SkinfoldUpdateRequest(DATE, two, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("skinfold.foldsMissing");
		nothingSaved();
	}

	@Test
	void afterCorrectingTheSexTheSessionStaysWithoutAResult() {
		found(skinfold(0));
		profile.setSex(Sex.FEMALE);

		assertThat(service.get(1L).folds()).isEqualTo(FOLDS);
		assertThat(service.get(1L).results()).isEmpty();
	}

	private void nothingSaved() {
		verify(repository, never()).save(any());
		verify(repository, never()).saveAndFlush(any());
	}

	private Skinfold found(Skinfold skinfold) {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.of(skinfold));
		return skinfold;
	}

	private static Skinfold skinfold(long version) {
		Skinfold skinfold = new Skinfold();
		skinfold.setId(1L);
		skinfold.setUserId(USER_ID);
		skinfold.setDate(DATE);
		skinfold.setFolds(FOLDS);
		skinfold.setVersion(version);
		return skinfold;
	}

	/** The database gives the id, which finds the weight. */
	private static Skinfold withId(Skinfold skinfold) {
		skinfold.setId(1L);
		return skinfold;
	}

	private static SkinfoldWeight weight() {
		return new SkinfoldWeight() {
			@Override
			public Long getSkinfoldId() {
				return 1L;
			}

			@Override
			public LocalDate getDate() {
				return DATE.minusDays(3);
			}

			@Override
			public BigDecimal getKilos() {
				return new BigDecimal("80.50");
			}
		};
	}
}
