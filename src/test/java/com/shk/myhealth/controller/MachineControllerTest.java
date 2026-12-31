package com.shk.myhealth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.shk.myhealth.dto.request.BodyCompositionRequest;
import com.shk.myhealth.entity.Machine;

class MachineControllerTest {

	@Test
	void eachMachineSaysItsFields() throws Exception {
		ControllerTestSupport.mockMvc(new MachineController()).perform(get("/api/v1/machines"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].machine").value("INBODY"))
				.andExpect(jsonPath("$[0].fields[0].name").value("waterLiters"))
				.andExpect(jsonPath("$[0].fields[0].required").value(false))
				.andExpect(jsonPath("$[0].fields[3].name").value("fatKilos"))
				.andExpect(jsonPath("$[0].fields[3].required").value(true))
				.andExpect(jsonPath("$[1].machine").value("SMARTBODY"))
				.andExpect(jsonPath("$[2].machine").value("OTHER"))
				.andExpect(jsonPath("$[2].fields[0].name").value("fatPercent"))
				.andExpect(jsonPath("$[2].fields[1].required").value(false));
	}

	/** A name with a mistake would show a field that the API ignores. */
	@Test
	void theFieldsAreTheOnesOfTheRequest() {
		List<String> request = Stream.of(BodyCompositionRequest.class.getRecordComponents())
				.map(RecordComponent::getName).filter(name -> !name.equals("machine")).toList();

		for (Machine machine : Machine.values()) {
			assertThat(machine.getFields()).doesNotHaveDuplicates().isSubsetOf(request);
		}
		assertThat(Machine.OTHER.getFields()).containsExactlyInAnyOrderElementsOf(request);
	}
}
