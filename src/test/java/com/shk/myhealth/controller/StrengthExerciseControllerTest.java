package com.shk.myhealth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.request.StrengthExerciseActiveRequest;
import com.shk.myhealth.dto.request.StrengthExerciseCreateRequest;
import com.shk.myhealth.dto.request.StrengthExerciseUpdateRequest;
import com.shk.myhealth.dto.response.OwnStrengthExerciseResponse;
import com.shk.myhealth.dto.response.StrengthExerciseListResponse;
import com.shk.myhealth.entity.MuscleGroup;
import com.shk.myhealth.entity.StrengthExercise;
import com.shk.myhealth.entity.StrengthType;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.StrengthExerciseService;

class StrengthExerciseControllerTest {

	private static final String PATH = "/api/v1/strength-exercises";
	private static final OwnStrengthExerciseResponse HANG = new OwnStrengthExerciseResponse(7L, "Hang",
			MuscleGroup.BACK, StrengthType.TIME, true, 2);

	private StrengthExerciseService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(StrengthExerciseService.class);
		mockMvc = ControllerTestSupport.mockMvc(new StrengthExerciseController(service));
	}

	@Test
	void theListHasTheTwoKinds() throws Exception {
		when(service.list()).thenReturn(new StrengthExerciseListResponse(
				List.of(new StrengthExerciseListResponse.Fixed(StrengthExercise.DIP)), List.of(HANG)));

		mockMvc.perform(get(PATH)).andExpect(status().isOk())
				.andExpect(jsonPath("$.fixed[0].exercise").value("DIP"))
				.andExpect(jsonPath("$.fixed[0].muscleGroup").value("CHEST"))
				.andExpect(jsonPath("$.fixed[0].type").value("BODY_WEIGHT"))
				.andExpect(jsonPath("$.own[0].id").value(7)).andExpect(jsonPath("$.own[0].name").value("Hang"));
	}

	@Test
	void createUpdateAndHide() throws Exception {
		when(service.create(new StrengthExerciseCreateRequest("Hang", MuscleGroup.BACK, StrengthType.TIME)))
				.thenReturn(HANG);
		when(service.update(7L, new StrengthExerciseUpdateRequest("Hang", MuscleGroup.BACK, StrengthType.TIME, 2L)))
				.thenReturn(HANG);
		when(service.changeActive(7L, new StrengthExerciseActiveRequest(false, 2L))).thenReturn(HANG);
		String body = """
				{"name": " Hang ", "muscleGroup": "BACK", "type": "TIME", "version": 2}""";

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(7));
		mockMvc.perform(put(PATH + "/7").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk()).andExpect(jsonPath("$.version").value(2));
		mockMvc.perform(patch(PATH + "/7/active").contentType(MediaType.APPLICATION_JSON)
				.content("{\"active\": false, \"version\": 2}")).andExpect(status().isOk());
	}

	@Test
	void anInvalidBodyIs400() throws Exception {
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"  \"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name.code").value("NotBlank"))
				.andExpect(jsonPath("$.errors.muscleGroup.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.type.code").value("NotNull"));
		verifyNoInteractions(service);
	}

	@Test
	void anUnknownOneIs404() throws Exception {
		when(service.changeActive(any(), any())).thenThrow(new ResourceNotFoundException("StrengthExercise", 9L));

		mockMvc.perform(patch(PATH + "/9/active").contentType(MediaType.APPLICATION_JSON)
				.content("{\"active\": false, \"version\": 0}")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("strengthExercise.notFound"));
	}
}
