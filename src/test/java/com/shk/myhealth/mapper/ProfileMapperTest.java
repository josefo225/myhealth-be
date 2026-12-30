package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.request.ProfileCreateRequest;
import com.shk.myhealth.dto.request.ProfileUpdateRequest;
import com.shk.myhealth.dto.response.ProfileResponse;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Profile;
import com.shk.myhealth.entity.Sex;

class ProfileMapperTest {

	private static final BigDecimal HEIGHT = new BigDecimal("175.5");
	private static final LocalDate BIRTH_DATE = LocalDate.of(1990, 5, 20);

	private final ProfileMapper mapper = Mappers.getMapper(ProfileMapper.class);

	@Test
	void createRequestToEntityAndResponse() {
		Profile profile = mapper.toEntity(
				new ProfileCreateRequest(HEIGHT, BIRTH_DATE, Sex.FEMALE, ActivityLevel.ON_YOUR_FEET));

		assertThat(profile.getId()).isNull();
		assertThat(profile.getUserId()).isNull();
		assertThat(mapper.toResponse(profile))
				.isEqualTo(new ProfileResponse(HEIGHT, BIRTH_DATE, Sex.FEMALE, ActivityLevel.ON_YOUR_FEET, 0));
	}

	@Test
	void updateNeverCopiesTheManagedFields() {
		UUID userId = UUID.randomUUID();
		Profile profile = new Profile();
		profile.setId(1L);
		profile.setUserId(userId);
		profile.setVersion(3);

		mapper.update(new ProfileUpdateRequest(HEIGHT, BIRTH_DATE, Sex.MALE, ActivityLevel.PHYSICAL_WORK, 9L), profile);

		assertThat(profile.getId()).isEqualTo(1L);
		assertThat(profile.getUserId()).isEqualTo(userId);
		assertThat(mapper.toResponse(profile))
				.isEqualTo(new ProfileResponse(HEIGHT, BIRTH_DATE, Sex.MALE, ActivityLevel.PHYSICAL_WORK, 3));
	}
}
