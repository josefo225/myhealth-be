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
import java.time.ZoneOffset;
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
import com.shk.myhealth.dto.request.BodyCompositionRequest;
import com.shk.myhealth.dto.request.WeightCreateRequest;
import com.shk.myhealth.dto.request.WeightUpdateRequest;
import com.shk.myhealth.dto.response.BodyCompositionResponse;
import com.shk.myhealth.dto.response.WeightResponse;
import com.shk.myhealth.entity.Machine;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.WeightMapper;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

@ExtendWith(MockitoExtension.class)
class WeightServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final BigDecimal KILOS = new BigDecimal("80.50");
	private static final WeightResponse RESPONSE = new WeightResponse(1L, DATE, KILOS, null, null, 0);
	private static final Pageable PAGE = PageRequest.of(0, 20);

	@Mock
	private WeightRepository repository;
	@Mock
	private ProfileRepository profileRepository;
	@Spy
	private WeightMapper mapper = Mappers.getMapper(WeightMapper.class);
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private WeightService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(repository.save(any())).thenAnswer(call -> call.getArgument(0));
		lenient().when(repository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void listReturnsTheUsersWeightsBetweenTheDates() {
		Weight weight = weight(0);
		when(repository.search(USER_ID, DATE, DATE.plusDays(7), true, PAGE)).thenReturn(new PageImpl<>(List.of(weight)));

		assertThat(service.list(DATE, DATE.plusDays(7), true, PAGE)).containsExactly(RESPONSE);
	}

	@Test
	void listWithoutWeightsIsEmpty() {
		when(repository.search(USER_ID, null, null, false, PAGE)).thenReturn(Page.empty());

		assertThat(service.list(null, null, false, PAGE)).isEmpty();
	}

	@Test
	void getReturnsTheWeight() {
		Weight weight = found(weight(0));

		assertThat(service.get(1L)).isEqualTo(RESPONSE);
	}

	@Test
	void anUnknownOrAnotherUsersWeightIsNotFound() {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.get(1L)).isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(DATE, KILOS, null, 0L)))
				.isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ResourceNotFoundException.class);
		verify(repository, never()).delete(any(Weight.class));
	}

	@Test
	void createSavesItForTheCurrentUser() {
		// Today in the time zone where the day starts first: some user can already be there.
		LocalDate today = LocalDate.now(ZoneOffset.ofHours(14));

		assertThat(service.create(new WeightCreateRequest(today, KILOS, null)))
				.isEqualTo(new WeightResponse(null, today, KILOS, null, null, 0));
		verify(repository).save(argThat(weight -> weight.getUserId() == USER_ID));
	}

	@Test
	void aFutureDateIsRejected() {
		LocalDate future = LocalDate.now(ZoneOffset.ofHours(14)).plusDays(1);

		assertThatThrownBy(() -> service.create(new WeightCreateRequest(future, KILOS, null)))
				.isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly("weight.futureDate", Map.of("date", future));
		found(weight(0));
		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(future, KILOS, null, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("weight.futureDate");
		verify(repository, never()).save(any());
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void aDateBefore1900IsRejected() {
		LocalDate typo = LocalDate.of(1899, 12, 31);

		assertThatThrownBy(() -> service.create(new WeightCreateRequest(typo, KILOS, null)))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("weight.dateTooOld", Map.of("date", typo, "min", LocalDate.of(1900, 1, 1)));
		found(weight(0));
		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(typo, KILOS, null, 0L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("weight.dateTooOld");
		verify(repository, never()).save(any());
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void aSecondWeightOnTheSameDayIsRejected() {
		when(repository.existsByUserIdAndDate(USER_ID, DATE)).thenReturn(true);

		assertThatThrownBy(() -> service.create(new WeightCreateRequest(DATE, KILOS, null)))
				.isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly("weight.dateTaken", Map.of("date", DATE));
		verify(repository, never()).save(any());
	}

	@Test
	void updateChangesTheWeight() {
		Weight weight = found(weight(2));
		weight.setKilos(BigDecimal.TEN);

		assertThat(service.update(1L, new WeightUpdateRequest(DATE, KILOS, null, 2L)))
				.isEqualTo(new WeightResponse(1L, DATE, KILOS, null, null, 2));
		verify(repository).saveAndFlush(weight);
	}

	@Test
	void theBmiUsesTheHeightOfTheProfile() {
		Profile profile = new Profile();
		profile.setHeightCm(new BigDecimal("175.0"));
		when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
		found(weight(0));

		// 80.5 / 1.75² = 26.29
		assertThat(service.get(1L).bmi()).isEqualByComparingTo("26.3");
	}

	@Test
	void theFatInPercentIsSavedInKilos() {
		BodyCompositionResponse body = service.create(withBody(body(null, "25", null))).composition();

		// 25 % of 80.5 = 20.125
		assertThat(body.machine()).isEqualTo(Machine.OTHER);
		assertThat(body.fatKilos()).isEqualByComparingTo("20.13");
		assertThat(body.percents().fat()).isEqualByComparingTo("25");
		assertThat(body.addsUp()).isFalse();
	}

	@Test
	void theFatIsRequired() {
		assertThatThrownBy(() -> service.create(withBody(body(null, null, null))))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("weight.fatMissing");
		verify(repository, never()).save(any());
	}

	@Test
	void correctingTheWeightKeepsThePercentThatWasTyped() {
		found(weight(0));

		// What was read (25 % of 80.5 = 20.13) is sent back with other kilos: 25 % of 85 = 21.25
		BodyCompositionResponse body = service.update(1L,
				new WeightUpdateRequest(DATE, new BigDecimal("85"), body("20.13", "25", null), 0L)).composition();

		assertThat(body.fatPercent()).isEqualByComparingTo("25");
		assertThat(body.fatKilos()).isEqualByComparingTo("21.25");
	}

	@Test
	void aPartCannotWeighMoreThanTheBody() {
		assertThat(service.create(withBody(body("20", null, "80.50"))).composition().waterLiters())
				.isEqualByComparingTo(KILOS);
		assertThatThrownBy(() -> service.create(withBody(body("20", null, "80.51"))))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args")
				.containsExactly("weight.partTooHeavy", Map.of("field", "waterLiters", "max", KILOS));
		assertThatThrownBy(() -> service.create(withBody(body("201", null, null))))
				.isInstanceOf(BusinessRuleException.class).extracting("args")
				.isEqualTo(Map.of("field", "fatKilos", "max", KILOS));
	}

	@Test
	void updateAddsAndRemovesTheMachinesValues() {
		Weight weight = found(weight(0));

		service.update(1L, new WeightUpdateRequest(DATE, KILOS, body("20", null, null), 0L));
		assertThat(weight.getComposition().fatKilos()).isEqualByComparingTo("20");

		service.update(1L, new WeightUpdateRequest(DATE, KILOS, null, 0L));
		assertThat(weight.getComposition()).isNull();
	}

	@Test
	void updateToADayWithAnotherWeightIsRejected() {
		found(weight(2));
		when(repository.existsByUserIdAndDateAndIdNot(USER_ID, DATE, 1L)).thenReturn(true);

		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(DATE, KILOS, null, 2L)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("weight.dateTaken");
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void updateWithAnOldVersionIsAConflict() {
		found(weight(2));

		assertThatThrownBy(() -> service.update(1L, new WeightUpdateRequest(DATE, KILOS, null, 1L)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void deleteRemovesTheWeight() {
		Weight weight = found(weight(0));

		service.delete(1L);

		verify(repository).delete(weight);
	}

	private static WeightCreateRequest withBody(BodyCompositionRequest body) {
		return new WeightCreateRequest(DATE, KILOS, body);
	}

	private static BodyCompositionRequest body(String fatKilos, String fatPercent, String waterLiters) {
		return new BodyCompositionRequest(Machine.OTHER, number(fatKilos), number(fatPercent), null, number(waterLiters),
				null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
	}

	private static BigDecimal number(String value) {
		return value == null ? null : new BigDecimal(value);
	}

	private Weight found(Weight weight) {
		when(repository.findByIdAndUserId(1L, USER_ID)).thenReturn(Optional.of(weight));
		return weight;
	}

	private static Weight weight(long version) {
		Weight weight = new Weight();
		weight.setId(1L);
		weight.setUserId(USER_ID);
		weight.setDate(DATE);
		weight.setKilos(KILOS);
		weight.setVersion(version);
		return weight;
	}
}
