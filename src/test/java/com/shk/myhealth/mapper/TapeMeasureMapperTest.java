package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.request.TapeMeasureCreateRequest;
import com.shk.myhealth.dto.request.TapeMeasureUpdateRequest;
import com.shk.myhealth.dto.response.TapeMeasureResponse;
import com.shk.myhealth.entity.Measures;
import com.shk.myhealth.entity.TapeMeasure;

class TapeMeasureMapperTest {

	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final Measures MEASURES = new Measures(BigDecimal.TEN, null, null, BigDecimal.TWO,
			null, null, null, null, null, null, null, null, null);

	private final TapeMeasureMapper mapper = Mappers.getMapper(TapeMeasureMapper.class);

	@Test
	void createRequestToEntity() {
		TapeMeasure tapeMeasure = mapper.toEntity(new TapeMeasureCreateRequest(DATE, MEASURES));

		assertThat(tapeMeasure.getId()).isNull();
		assertThat(tapeMeasure.getUserId()).isNull();
		assertThat(tapeMeasure.getDate()).isEqualTo(DATE);
		assertThat(tapeMeasure.getMeasures()).isEqualTo(MEASURES);
	}

	@Test
	void updateNeverCopiesTheManagedFields() {
		UUID userId = UUID.randomUUID();
		TapeMeasure tapeMeasure = new TapeMeasure();
		tapeMeasure.setId(1L);
		tapeMeasure.setUserId(userId);
		tapeMeasure.setVersion(3);

		mapper.update(new TapeMeasureUpdateRequest(DATE, MEASURES, 9L), tapeMeasure);

		assertThat(tapeMeasure.getUserId()).isEqualTo(userId);
		assertThat(mapper.toResponse(tapeMeasure, BigDecimal.ONE))
				.isEqualTo(new TapeMeasureResponse(1L, DATE, MEASURES, BigDecimal.ONE, 3));
	}
}
