package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.request.SkinfoldCreateRequest;
import com.shk.myhealth.dto.request.SkinfoldUpdateRequest;
import com.shk.myhealth.dto.response.SkinfoldResponse;
import com.shk.myhealth.entity.Folds;
import com.shk.myhealth.entity.Skinfold;

class SkinfoldMapperTest {

	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final Folds FOLDS = new Folds(BigDecimal.TEN, null, null, null, BigDecimal.TWO, null, BigDecimal.ONE);

	private final SkinfoldMapper mapper = Mappers.getMapper(SkinfoldMapper.class);

	@Test
	void createRequestToEntity() {
		Skinfold skinfold = mapper.toEntity(new SkinfoldCreateRequest(DATE, FOLDS));

		assertThat(skinfold.getId()).isNull();
		assertThat(skinfold.getUserId()).isNull();
		assertThat(skinfold.getDate()).isEqualTo(DATE);
		assertThat(skinfold.getFolds()).isEqualTo(FOLDS);
	}

	@Test
	void updateNeverCopiesTheManagedFields() {
		UUID userId = UUID.randomUUID();
		Skinfold skinfold = new Skinfold();
		skinfold.setId(1L);
		skinfold.setUserId(userId);
		skinfold.setVersion(3);

		mapper.update(new SkinfoldUpdateRequest(DATE, FOLDS, 9L), skinfold);

		assertThat(skinfold.getUserId()).isEqualTo(userId);
		assertThat(mapper.toResponse(skinfold, List.of(), BigDecimal.TEN, DATE.minusDays(1)))
				.isEqualTo(new SkinfoldResponse(1L, DATE, FOLDS, List.of(), BigDecimal.TEN, DATE.minusDays(1), 3));
	}
}
