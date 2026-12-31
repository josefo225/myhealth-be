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
import com.shk.myhealth.dto.request.TapeMeasureCreateRequest;
import com.shk.myhealth.dto.request.TapeMeasureUpdateRequest;
import com.shk.myhealth.dto.response.TapeMeasureResponse;
import com.shk.myhealth.entity.Measures;
import com.shk.myhealth.entity.TapeMeasure;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.TapeMeasureMapper;
import com.shk.myhealth.repository.TapeMeasureRepository;

@ExtendWith(MockitoExtension.class)
class TapeMeasureServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final Pageable PAGE = PageRequest.of(0, 20);
	private static final Measures WAIST = measures("85.5", null);

	@Mock
	private TapeMeasureRepository repository;
	@Spy
	private TapeMeasureMapper mapper = Mappers.getMapper(TapeMeasureMapper.class);
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private TapeMeasureService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
		lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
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
				.extracting("code").isEqualTo("tapeMeasure.notFound");
		assertThatThrownBy(() -> service.update(1L, new TapeMeasureUpdateRequest(DATE, WAIST, 0L)))
				.isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ResourceNotFoundException.class);
		verify(repository, never()).delete(any(TapeMeasure.class));
	}

	@Test
	void createSavesItForTheCurrentUser() {
		TapeMeasureResponse response = service.create(new TapeMeasureCreateRequest(DATE, WAIST));

		assertThat(response.date()).isEqualTo(DATE);
		assertThat(response.measures()).isEqualTo(WAIST);
		verify(repository).save(argThat(saved -> saved.getUserId() == USER_ID));
	}

	@Test
	void aWrongDateIsRejected() {
		LocalDate typo = LocalDate.of(1899, 12, 31);
		found(tapeMeasure(0));

		assertThatThrownBy(() -> service.create(new TapeMeasureCreateRequest(typo, WAIST)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("tapeMeasure.dateTooOld");
		assertThatThrownBy(() -> service.update(1L, new TapeMeasureUpdateRequest(typo, WAIST, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("tapeMeasure.dateTooOld");
		nothingSaved();
	}

	@Test
	void aSecondOneOnTheSameDayIsRejected() {
		when(repository.existsByUserIdAndDate(USER_ID, DATE)).thenReturn(true);
		found(tapeMeasure(0));
		when(repository.existsByUserIdAndDateAndIdNot(USER_ID, DATE, 1L)).thenReturn(true);

		assertThatThrownBy(() -> service.create(new TapeMeasureCreateRequest(DATE, WAIST)))
				.isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly("tapeMeasure.dateTaken", Map.of("date", DATE));
		assertThatThrownBy(() -> service.update(1L, new TapeMeasureUpdateRequest(DATE, WAIST, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("tapeMeasure.dateTaken");
		nothingSaved();
	}

	@Test
	void updateWithAnOldVersionIsAConflict() {
		found(tapeMeasure(2));

		assertThatThrownBy(() -> service.update(1L, new TapeMeasureUpdateRequest(DATE, WAIST, 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		nothingSaved();
	}

	@Test
	void deleteRemovesIt() {
		TapeMeasure tapeMeasure = found(tapeMeasure(0));

		service.delete(1L);

		verify(repository).delete(tapeMeasure);
	}

	@Test
	void listReturnsTheUsersMeasuresBetweenTheDates() {
		when(repository.search(USER_ID, DATE, DATE.plusDays(7), PAGE))
				.thenReturn(new PageImpl<>(List.of(tapeMeasure(0))));

		assertThat(service.list(DATE, DATE.plusDays(7), PAGE))
				.containsExactly(new TapeMeasureResponse(1L, DATE, WAIST, null, 0));
	}

	@Test
	void updateChangesEverythingAndCalculatesTheRatio() {
		TapeMeasure tapeMeasure = found(tapeMeasure(2));
		Measures both = measures("85.5", "98");

		assertThat(service.update(1L, new TapeMeasureUpdateRequest(DATE.plusDays(1), both, 2L)))
				.isEqualTo(new TapeMeasureResponse(1L, DATE.plusDays(1), both, new BigDecimal("0.87"), 2));
		verify(repository).saveAndFlush(tapeMeasure);
	}

	@Test
	void atLeastOneMeasureIsRequired() {
		found(tapeMeasure(0));

		assertThatThrownBy(() -> service.create(new TapeMeasureCreateRequest(DATE, measures(null, null))))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("tapeMeasure.empty");
		assertThatThrownBy(() -> service.update(1L, new TapeMeasureUpdateRequest(DATE, measures(null, null), 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("tapeMeasure.empty");
		nothingSaved();
	}

	private void nothingSaved() {
		verify(repository, never()).save(any());
		verify(repository, never()).saveAndFlush(any());
	}

	private TapeMeasure found(TapeMeasure tapeMeasure) {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.of(tapeMeasure));
		return tapeMeasure;
	}

	private static TapeMeasure tapeMeasure(long version) {
		TapeMeasure tapeMeasure = new TapeMeasure();
		tapeMeasure.setId(1L);
		tapeMeasure.setUserId(USER_ID);
		tapeMeasure.setDate(DATE);
		tapeMeasure.setMeasures(WAIST);
		tapeMeasure.setVersion(version);
		return tapeMeasure;
	}

	private static Measures measures(String waist, String hips) {
		return new Measures(null, null, null, waist == null ? null : new BigDecimal(waist),
				hips == null ? null : new BigDecimal(hips), null, null, null, null, null, null, null, null);
	}
}
