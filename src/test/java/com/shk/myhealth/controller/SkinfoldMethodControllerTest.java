package com.shk.myhealth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.shk.myhealth.entity.Folds;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.SkinfoldMethod;

class SkinfoldMethodControllerTest {

	@Test
	void eachMethodSaysItsFolds() throws Exception {
		ControllerTestSupport.mockMvc(new SkinfoldMethodController()).perform(get("/api/v1/skinfold-methods"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].method").value("JACKSON_POLLOCK_3"))
				.andExpect(jsonPath("$[0].maleFolds[0]").value("chestMm"))
				.andExpect(jsonPath("$[0].femaleFolds[0]").value("tricepsMm"))
				.andExpect(jsonPath("$[1].method").value("JACKSON_POLLOCK_7"))
				.andExpect(jsonPath("$[1].maleFolds.length()").value(7));
	}

	/** A name with a mistake would ask for a fold that the API ignores. */
	@Test
	void theFoldsAreTheOnesOfTheRequest() {
		List<String> request = Stream.of(Folds.class.getRecordComponents()).map(RecordComponent::getName).toList();

		for (Sex sex : Sex.values()) {
			assertThat(SkinfoldMethod.JACKSON_POLLOCK_3.getFolds(sex)).hasSize(3).isSubsetOf(request);
			assertThat(SkinfoldMethod.JACKSON_POLLOCK_7.getFolds(sex)).containsExactlyInAnyOrderElementsOf(request);
		}
	}
}
