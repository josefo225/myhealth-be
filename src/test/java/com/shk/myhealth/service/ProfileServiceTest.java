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
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.ProfileCreateRequest;
import com.shk.myhealth.dto.request.ProfileUpdateRequest;
import com.shk.myhealth.dto.response.ProfileResponse;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Meal;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.ProfileMapper;
import com.shk.myhealth.repository.MealRepository;
import com.shk.myhealth.repository.ProfileRepository;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);
	private static final ProfileResponse RESPONSE = new ProfileResponse(new BigDecimal("175.0"),
			LocalDate.of(1990, 5, 20), Sex.MALE, ActivityLevel.LIGHT_MOVEMENT, Set.of(), Set.of(), false, 1);

	@Mock
	private ProfileRepository repository;
	@Mock
	private MealRepository mealRepository;
	@Captor
	private ArgumentCaptor<List<Meal>> meals;
	@Mock
	private ProfileMapper mapper;
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private ProfileService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
	}

	@Test
	void getReturnsTheUsersProfile() {
		Profile profile = profile(1);
		when(repository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
		when(mapper.toResponse(profile)).thenReturn(RESPONSE);

		assertThat(service.get()).isEqualTo(RESPONSE);
	}

	@Test
	void getWithoutAProfileIsNotFound() {
		when(repository.findByUserId(USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(service::get).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code").isEqualTo("profile.notFound");
	}

	@Test
	void createSavesItForTheCurrentUser() {
		ProfileCreateRequest request = createRequest(TODAY.minusYears(18));
		Profile profile = new Profile();
		when(mapper.toEntity(request)).thenReturn(profile);
		when(repository.save(profile)).thenReturn(profile);
		when(mapper.toResponse(profile)).thenReturn(RESPONSE);

		assertThat(service.create(request)).isEqualTo(RESPONSE);
		verify(mealRepository).saveAll(meals.capture());
		assertThat(meals.getValue()).extracting(Meal::getName).containsExactly("BREAKFAST", "LUNCH", "DINNER", "SNACK");
		assertThat(meals.getValue()).extracting(Meal::getPosition).containsExactly(0, 1, 2, 3);
		assertThat(meals.getValue()).extracting(Meal::getUserId).containsOnly(USER_ID);
		assertThat(profile.getUserId()).isEqualTo(USER_ID);
	}

	@Test
	void aSecondProfileIsRejected() {
		when(repository.existsByUserId(USER_ID)).thenReturn(true);

		assertThatThrownBy(() -> service.create(createRequest(LocalDate.of(1990, 5, 20))))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("profile.exists");
		verify(repository, never()).save(any());
	}

	@Test
	void onlyAgesFrom18To120AreAccepted() {
		for (LocalDate birthDate : new LocalDate[] { TODAY.minusYears(18).plusDays(1), TODAY.plusDays(1),
				TODAY.minusYears(121) }) {
			assertThatThrownBy(() -> service.create(createRequest(birthDate)))
					.isInstanceOf(BusinessRuleException.class)
					.extracting("code", "args").containsExactly("profile.age", Map.of("min", 18, "max", 120));
		}
		verify(repository, never()).save(any());
	}

	@Test
	void updateChangesTheProfile() {
		Profile profile = profile(3);
		ProfileUpdateRequest request = updateRequest(LocalDate.of(1990, 5, 20), 3);
		when(repository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
		when(repository.saveAndFlush(profile)).thenReturn(profile);
		when(mapper.toResponse(profile)).thenReturn(RESPONSE);

		assertThat(service.update(request)).isEqualTo(RESPONSE);
		verify(mapper).update(request, profile);
	}

	@Test
	void updateWithAnOldVersionIsAConflict() {
		when(repository.findByUserId(USER_ID)).thenReturn(Optional.of(profile(3)));

		assertThatThrownBy(() -> service.update(updateRequest(LocalDate.of(1990, 5, 20), 2)))
				.isInstanceOf(ObjectOptimisticLockingFailureException.class);
		verify(repository, never()).saveAndFlush(any());
	}

	@Test
	void updateChecksTheAgeToo() {
		Profile profile = profile(3);
		when(repository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));

		assertThatThrownBy(() -> service.update(updateRequest(TODAY.minusYears(17), 3)))
				.isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo("profile.age");
		verify(mapper, never()).update(any(), any());
	}

	private static Profile profile(long version) {
		Profile profile = new Profile();
		profile.setId(1L);
		profile.setUserId(USER_ID);
		profile.setVersion(version);
		return profile;
	}

	private static ProfileCreateRequest createRequest(LocalDate birthDate) {
		return new ProfileCreateRequest(new BigDecimal("175"), birthDate, Sex.MALE, ActivityLevel.LIGHT_MOVEMENT,
				Set.of(), Set.of(), false);
	}

	private static ProfileUpdateRequest updateRequest(LocalDate birthDate, long version) {
		return new ProfileUpdateRequest(new BigDecimal("175"), birthDate, Sex.MALE, ActivityLevel.LIGHT_MOVEMENT,
				Set.of(), Set.of(), false, version);
	}
}
