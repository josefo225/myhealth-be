package com.shk.myhealth.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import com.shk.myhealth.dto.request.BodyCompositionRequest;
import com.shk.myhealth.dto.request.WeightCreateRequest;
import com.shk.myhealth.dto.request.WeightUpdateRequest;
import com.shk.myhealth.dto.response.BodyCompositionResponse;
import com.shk.myhealth.dto.response.WeightResponse;
import com.shk.myhealth.entity.BodyComposition;
import com.shk.myhealth.entity.Machine;
import com.shk.myhealth.entity.Weight;

class WeightMapperTest {

	private static final LocalDate DATE = LocalDate.of(2026, 1, 5);
	private static final BigDecimal KILOS = new BigDecimal("80.50");

	private final WeightMapper mapper = Mappers.getMapper(WeightMapper.class);

	@Test
	void createRequestToEntity() {
		Weight weight = mapper.toEntity(new WeightCreateRequest(DATE, KILOS, null));

		assertThat(weight.getId()).isNull();
		assertThat(weight.getUserId()).isNull();
		assertThat(weight.getDate()).isEqualTo(DATE);
		assertThat(weight.getKilos()).isEqualTo(KILOS);
	}

	@Test
	void updateNeverCopiesTheManagedFields() {
		UUID userId = UUID.randomUUID();
		Weight weight = new Weight();
		weight.setId(1L);
		weight.setUserId(userId);
		weight.setVersion(3);

		mapper.update(new WeightUpdateRequest(DATE, KILOS, null, 9L), weight);

		assertThat(weight.getUserId()).isEqualTo(userId);
		assertThat(mapper.toResponse(weight, null, null)).isEqualTo(new WeightResponse(1L, DATE, KILOS, null, null, 3));
	}

	/** Every value has a different number, so two mixed fields fail. */
	@Test
	void theMachinesValuesKeepTheirPlace() throws Exception {
		Object[] values = new Object[21];
		values[0] = Machine.INBODY;
		for (int i = 1; i < values.length; i++) {
			values[i] = BigDecimal.valueOf(i);
		}
		BodyCompositionRequest request = (BodyCompositionRequest) BodyCompositionRequest.class
				.getDeclaredConstructors()[0].newInstance(values);

		BodyComposition entity = mapper.toEntity(request, new BigDecimal("50"));
		BodyCompositionResponse response = mapper.toResponse(entity, null, true);

		assertThat(entity.fatKilos()).isEqualTo("50");
		assertThat(response.addsUp()).isTrue();
		assertThat(response).usingRecursiveComparison().ignoringFields("fatKilos", "percents", "addsUp")
				.isEqualTo(request);
	}
}
