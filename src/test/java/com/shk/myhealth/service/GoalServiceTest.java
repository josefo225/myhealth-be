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

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import com.shk.myhealth.config.CurrentUser;
import com.shk.myhealth.dto.request.GoalCreateRequest;
import com.shk.myhealth.dto.response.CurrentGoalResponse;
import com.shk.myhealth.dto.response.GoalResponse;
import com.shk.myhealth.dto.response.GoalSuggestionResponse;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Goal;
import com.shk.myhealth.entity.GoalType;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.Weight;
import com.shk.myhealth.exception.BusinessRuleException;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.mapper.GoalMapper;
import com.shk.myhealth.repository.GoalRepository;
import com.shk.myhealth.repository.ProfileRepository;
import com.shk.myhealth.repository.WeightRepository;

@ExtendWith(MockitoExtension.class)
class GoalServiceTest {

	private static final UUID USER_ID = UUID.randomUUID();
	private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);
	private static final LocalDate WEIGHT_DATE = LocalDate.of(2026, 1, 5);

	@Mock
	private GoalRepository goalRepository;
	@Mock
	private ProfileRepository profileRepository;
	@Mock
	private WeightRepository weightRepository;
	@Spy
	private GoalMapper goalMapper = Mappers.getMapper(GoalMapper.class);
	@Mock
	private CurrentUser currentUser;
	@InjectMocks
	private GoalService service;

	@BeforeEach
	void setUp() {
		lenient().when(currentUser.id()).thenReturn(USER_ID);
		lenient().when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile(Sex.MALE)));
		lenient().when(weightRepository.findFirstByUserIdOrderByDateDesc(USER_ID)).thenReturn(Optional.of(weight()));
		lenient().when(goalRepository.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
	}

	@Test
	void listReturnsTheUsersGoals() {
		PageRequest page = PageRequest.of(0, 20);
		when(goalRepository.search(USER_ID, page)).thenReturn(new PageImpl<>(List.of(goal(2000, TODAY))));

		assertThat(service.list(page)).containsExactly(new GoalResponse(1L, GoalType.LOSE, 250, 2000, TODAY));
	}

	@Test
	void currentSaysIfTheTargetIsBelowTheLimit() {
		when(goalRepository.findFirstByUserIdOrderByStartDateDesc(USER_ID))
				.thenReturn(Optional.of(goal(1500, TODAY)), Optional.of(goal(1499, TODAY)));

		assertThat(service.current())
				.isEqualTo(new CurrentGoalResponse(1L, GoalType.LOSE, 250, 1500, TODAY, 1500, false));
		assertThat(service.current())
				.isEqualTo(new CurrentGoalResponse(1L, GoalType.LOSE, 250, 1499, TODAY, 1500, true));
	}

	@Test
	void currentWithoutAGoalIsNotFound() {
		when(goalRepository.findFirstByUserIdOrderByStartDateDesc(USER_ID)).thenReturn(Optional.empty());

		assertThatThrownBy(service::current).isInstanceOf(ResourceNotFoundException.class)
				.extracting("code").isEqualTo("goal.notFound");
	}

	@Test
	void suggestUsesTheLastWeightAndTheDefaultSpeed() {
		// 35 years: (10 x 80 + 6.25 x 175 - 5 x 35 + 5) x 1.5 = 2585.625
		assertThat(service.suggest(GoalType.LOSE, null)).isEqualTo(new GoalSuggestionResponse(GoalType.LOSE, 250,
				2586, 2310, 1600, false, -250, new BigDecimal("80.00"), WEIGHT_DATE));
		verify(goalRepository, never()).saveAndFlush(any());
	}

	@Test
	void maintainingHasNoSpeed() {
		assertThat(service.suggest(GoalType.MAINTAIN, null).gramsPerWeek()).isNull();
		assertCode("goal.speedNotAllowed", () -> service.suggest(GoalType.MAINTAIN, 250));
		assertCode("goal.speedNotAllowed",
				() -> service.create(new GoalCreateRequest(GoalType.MAINTAIN, 250, 2500, TODAY)));
	}

	@Test
	void withoutAWeightOrAProfileItSaysWhichOneIsMissing() {
		when(weightRepository.findFirstByUserIdOrderByDateDesc(USER_ID)).thenReturn(Optional.empty());
		assertCode("goal.weightMissing", () -> service.suggest(GoalType.LOSE, 250));
		assertCode("goal.weightMissing", () -> service.create(request(2000, TODAY)));

		when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.empty());
		assertCode("goal.profileMissing", () -> service.suggest(GoalType.LOSE, 250));
		assertCode("goal.profileMissing", () -> service.create(request(2000, TODAY)));
	}

	@Test
	void createSavesItForTheCurrentUserWithTheDefaultSpeed() {
		assertThat(service.create(new GoalCreateRequest(GoalType.GAIN, null, 2860, TODAY)))
				.isEqualTo(new GoalResponse(null, GoalType.GAIN, 250, 2860, TODAY));

		verify(goalRepository).saveAndFlush(argThat(goal -> goal.getUserId() == USER_ID));
	}

	@Test
	void createOnTheSameDayReplacesTheGoal() {
		Goal existing = goal(2000, TODAY);
		when(goalRepository.findFirstByUserIdOrderByStartDateDesc(USER_ID)).thenReturn(Optional.of(existing));

		assertThat(service.create(new GoalCreateRequest(GoalType.MAINTAIN, null, 2590, TODAY)))
				.isEqualTo(new GoalResponse(1L, GoalType.MAINTAIN, null, 2590, TODAY));
		verify(goalRepository).saveAndFlush(existing);
	}

	@Test
	void createOnALaterDayKeepsThePreviousGoal() {
		Goal previous = goal(2000, TODAY.minusDays(1));
		when(goalRepository.findFirstByUserIdOrderByStartDateDesc(USER_ID)).thenReturn(Optional.of(previous));

		service.create(request(2100, TODAY));

		verify(goalRepository).saveAndFlush(argThat(goal -> goal != previous && goal.getId() == null));
		assertThat(previous.getTargetKcal()).isEqualTo(2000);
	}

	@Test
	void aTargetFasterThanTheHealthLimitIsRejected() {
		// The man burns 2585.6: 900 g a week are 990 kcal less a day
		assertThatThrownBy(() -> service.create(request(1599, TODAY))).isInstanceOf(BusinessRuleException.class)
				.extracting("code", "args").containsExactly("goal.targetTooLow", Map.of("min", 1600));
		assertThat(service.create(request(1600, TODAY)).targetKcal()).isEqualTo(1600);

		when(profileRepository.findByUserId(USER_ID)).thenReturn(Optional.of(profile(Sex.FEMALE)));
		// 1557.75 x 1.5 - 990 = 1346.6
		assertCode("goal.targetTooLow", () -> service.create(request(1349, TODAY)));
		assertThat(service.create(request(1350, TODAY)).targetKcal()).isEqualTo(1350);
	}

	@Test
	void itMustStartTodaySomewhereInTheWorld() {
		LocalDate first = LocalDate.now(ZoneOffset.ofHours(-12));
		LocalDate last = LocalDate.now(ZoneOffset.ofHours(14));

		assertThat(service.create(request(2000, first)).startDate()).isEqualTo(first);
		assertThat(service.create(request(2000, last)).startDate()).isEqualTo(last);
		assertCode("goal.startDateNotToday", () -> service.create(request(2000, first.minusDays(1))));
		assertCode("goal.startDateNotToday", () -> service.create(request(2000, last.plusDays(1))));
	}

	@Test
	void itCannotStartBeforeTheCurrentGoal() {
		LocalDate first = LocalDate.now(ZoneOffset.ofHours(-12));
		when(goalRepository.findFirstByUserIdOrderByStartDateDesc(USER_ID))
				.thenReturn(Optional.of(goal(2000, first.plusDays(1))));

		assertCode("goal.beforeCurrent", () -> service.create(request(2000, first)));
		verify(goalRepository, never()).saveAndFlush(any());
	}

	private static void assertCode(String code, ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOf(BusinessRuleException.class).extracting("code").isEqualTo(code);
	}

	private static GoalCreateRequest request(int targetKcal, LocalDate startDate) {
		return new GoalCreateRequest(GoalType.LOSE, 250, targetKcal, startDate);
	}

	private static Goal goal(int targetKcal, LocalDate startDate) {
		Goal goal = new Goal();
		goal.setId(1L);
		goal.setUserId(USER_ID);
		goal.setType(GoalType.LOSE);
		goal.setGramsPerWeek(250);
		goal.setTargetKcal(targetKcal);
		goal.setStartDate(startDate);
		return goal;
	}

	private static Profile profile(Sex sex) {
		Profile profile = new Profile();
		profile.setHeightCm(new BigDecimal("175.0"));
		profile.setBirthDate(TODAY.minusYears(35));
		profile.setSex(sex);
		profile.setActivityLevel(ActivityLevel.LIGHT_MOVEMENT);
		return profile;
	}

	private static Weight weight() {
		Weight weight = new Weight();
		weight.setKilos(new BigDecimal("80.00"));
		weight.setDate(WEIGHT_DATE);
		return weight;
	}
}
