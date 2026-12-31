package com.shk.myhealth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.response.ExerciseEstimateResponse;
import com.shk.myhealth.entity.Exercise;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

@ExtendWith(MockitoExtension.class)
class ExerciseServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate DATE = LocalDate.of(2026, 1, 10);
	private static final LocalDate WEIGHT_DATE = LocalDate.of(2026, 1, 5);

	private final Profile profile = new Profile();

	@Mock
	private ProfileRepository profileRepository;
	@Mock
	private WeightRepository weightRepository;
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private ExerciseService service;

	@BeforeEach
	void setUp() {
		Weight weight = new Weight();
		weight.setKilos(new BigDecimal("80.00"));
		weight.setDate(WEIGHT_DATE);
		profile.setBirthDate(LocalDate.of(1990, 5, 20));
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile));
		lenient().when(weightRepository.findFirstByUserIdAndDateLessThanEqualOrderByDateDesc(USER_ID, DATE))
				.thenReturn(Optional.of(weight));
	}

	@Test
	void estimateUsesTheWeightOfThatDay() {
		// (9.3 - 1) x 80 x 0.5 = 332
		assertThat(service.estimate(Exercise.RUNNING, "KMH_10", 30, DATE)).isEqualTo(new ExerciseEstimateResponse(
				Exercise.RUNNING, "KMH_10", 30, DATE, 332, new BigDecimal("80.00"), WEIGHT_DATE, false));
	}

	@Test
	void theCaloriesAreRoundedAtTheEnd() {
		// (2.8 - 1) x 80 / 60 = 2.4 for 1 minute, and 16.8 for 7
		assertThat(service.estimate(Exercise.WALKING, "SLOW", 1, DATE).kcal()).isEqualTo(2);
		assertThat(service.estimate(Exercise.WALKING, "SLOW", 7, DATE).kcal()).isEqualTo(17);
	}

	@Test
	void outsideTheAgesOfTheCompendiumItIsMarked() {
		// The age is the one on the day of the exercise.
		assertThat(outsideStudyAge(DATE.minusYears(19).plusDays(1))).isTrue();
		assertThat(outsideStudyAge(DATE.minusYears(19))).isFalse();
		assertThat(outsideStudyAge(DATE.minusYears(60).plusDays(1))).isFalse();
		assertThat(outsideStudyAge(DATE.minusYears(60))).isTrue();
	}

	@Test
	void aLevelOfAnotherExerciseIsUnknown() {
		assertRejected("KMH_10", DATE, "exercise.levelUnknown", Map.of("exercise", Exercise.WALKING));
	}

	@Test
	void aFutureDateIsRejected() {
		LocalDate future = LocalDate.now(ZoneOffset.ofHours(14)).plusDays(1);

		assertRejected("SLOW", future, "exercise.futureDate", Map.of("date", future));
	}

	@Test
	void itNeedsAProfileAndAWeightUpToThatDay() {
		LocalDate before = WEIGHT_DATE.minusDays(1);
		assertRejected("SLOW", before, "exercise.weightMissing", Map.of("date", before));

		when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
		assertRejected("SLOW", DATE, "exercise.profileMissing", Map.of());
	}

	private boolean outsideStudyAge(LocalDate birthDate) {
		profile.setBirthDate(birthDate);
		return service.estimate(Exercise.WALKING, "SLOW", 30, DATE).outsideStudyAge();
	}

	private void assertRejected(String level, LocalDate date, String code, Map<String, Object> args) {
		assertThatThrownBy(() -> service.estimate(Exercise.WALKING, level, 30, date))
				.isInstanceOf(BusinessRuleException.class).extracting("code", "args").containsExactly(code, args);
	}
}
