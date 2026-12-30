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
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.WeightCreateRequest;
import com.shk.myhealth.dto.request.WeightUpdateRequest;
import com.shk.myhealth.dto.response.WeightResponse;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.WeightMapper;
import com.shk.myhealth.repository.WeightRepository;

@ExtendWith(MockitoExtension.class)
class WeightServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final BigDecimal KILOS = new BigDecimal("80.50");
	private static final WeightResponse RESPONSE = new WeightResponse(1L, DATE, KILOS, 0);
	private static final Pageable PAGE = PageRequest.of(0, 20);

	@Mock
	private WeightRepository repository;
	@Mock
	private WeightMapper mapper;
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private WeightService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
	}

	@Test
	void listReturnsTheUsersWeightsBetweenTheDates() {
		Weight weight = weight(0);
		when(repository.search(USER_ID, DATE, DATE.plusDays(7), PAGE)).thenReturn(new PageImpl<>(List.of(weight)));
		when(mapper.toResponse(weight)).thenReturn(RESPONSE);

		assertThat(service.list(DATE, DATE.plusDays(7), PAGE)).containsExactly(RESPONSE);
	}

	@Test
	void listWithoutWeightsIsEmpty() {
		when(repository.search(USER_ID, null, null, PAGE)).thenReturn(Page.empty());

		assertThat(service.list(null, null, PAGE)).isEmpty();
	}

	@Test
	void getReturnsTheWeight() {
		Weight weight = found(weight(0));
		when(mapper.toResponse(weight)).thenReturn(RESPONSE);

		assertThat(service.get(1L)).isEqualTo(RESPONSE);
	}

	@Test
	void anUnknownOrAnotherUsersWeightIsNotFound() {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(1L)).isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(DATE, KILOS, 0L)))
				.isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ResourceNotFoundException.class);
		verify(repository, never()).delete(any(Weight.class));
	}

	@Test
	void createSavesItForTheCurrentUser() {
		// Today in the time zone where the day starts first: some user can already be there.
		WeightCreateRequest request = new WeightCreateRequest(LocalDate.now(ZoneOffset.ofHours(14)), KILOS);
		Weight weight = new Weight();
		when(mapper.toEntity(request)).thenReturn(weight);
		when(repository.save(weight)).thenReturn(weight);
		when(mapper.toResponse(weight)).thenReturn(RESPONSE);

		assertThat(service.create(request)).isEqualTo(RESPONSE);
		assertThat(weight.getUserId()).isEqualTo(USER_ID);
	}

	@Test
	void aFutureDateIsRejected() {
		LocalDate future = LocalDate.now(ZoneOffset.ofHours(14)).plusDays(1);

		assertThatThrownBy(() -> service.create(new WeightCreateRequest(future, KILOS)))
				.isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly("weight.futureDate", Map.of("date", future));
		found(weight(0));
		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(future, KILOS, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("weight.futureDate");
		verify(repository, never()).save(any());
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void aDateBefore1900IsRejected() {
		LocalDate typo = LocalDate.of(1899, 12, 31);

		assertThatThrownBy(() -> service.create(new WeightCreateRequest(typo, KILOS)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("weight.dateTooOld", Map.of("date", typo, "min", LocalDate.of(1900, 1, 1)));
		found(weight(0));
		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(typo, KILOS, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("weight.dateTooOld");
		verify(repository, never()).save(any());
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void aSecondWeightOnTheSameDayIsRejected() {
		when(repository.existsByUserIdAndDate(USER_ID, DATE)).thenReturn(true);

		assertThatThrownBy(() -> service.create(new WeightCreateRequest(DATE, KILOS)))
				.isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly("weight.dateTaken", Map.of("date", DATE));
		verify(repository, never()).save(any());
	}

	@Test
	void updateChangesTheWeight() {
		Weight weight = found(weight(2));
		WeightUpdateRequest request = new WeightUpdateRequest(DATE, KILOS, 2L);
		when(repository.saveAndFlush(weight)).thenReturn(weight);
		when(mapper.toResponse(weight)).thenReturn(RESPONSE);

		assertThat(service.update(1L, request)).isEqualTo(RESPONSE);
		verify(mapper).update(request, weight);
	}

	@Test
	void updateToADayWithAnotherWeightIsRejected() {
		found(weight(2));
		when(repository.existsByUserIdAndDateAndIdNot(USER_ID, DATE, 1L)).thenReturn(true);

		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(DATE, KILOS, 2L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("weight.dateTaken");
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void updateWithAnOldVersionIsAConflict() {
		found(weight(2));

		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(DATE, KILOS, 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void deleteRemovesTheWeight() {
		Weight weight = found(weight(0));

		service.delete(1L);

		verify(repository).delete(weight);
	}

	private Weight found(Weight weight) {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.of(weight));
		return weight;
	}

	private static Weight weight(long version) {
		Weight weight = new Weight();
		weight.setId(1L);
		weight.setUserId(USER_ID);
		weight.setVersion(version);
		return weight;
	}
}
