package com.shk.myhealth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.dto.request.ProfileCreateRequest;
import com.shk.myhealth.dto.request.ProfileUpdateRequest;
import com.shk.myhealth.dto.response.ProfileResponse;
import com.shk.myhealth.entity.ActivityLevel;
import com.shk.myhealth.entity.Machine;
import com.shk.myhealth.entity.Sex;
import com.shk.myhealth.entity.SkinfoldMethod;
import com.shk.myhealth.exception.ResourceNotFoundException;
import com.shk.myhealth.service.ProfileService;

class ProfileControllerTest {

	private static final String PATH = "/api/v1/profile";
	private static final BigDecimal HEIGHT = new BigDecimal("175.5");
	private static final LocalDate BIRTH_DATE = LocalDate.of(1990, 5, 20);
	private static final ProfileResponse RESPONSE = new ProfileResponse(HEIGHT, BIRTH_DATE, Sex.MALE,
			ActivityLevel.LIGHT_MOVEMENT, Set.of(Machine.INBODY), Set.of(SkinfoldMethod.JACKSON_POLLOCK_3), true, 2);

	private ProfileService service;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		service = mock(ProfileService.class);
		mockMvc = ControllerTestSupport.mockMvc(new ProfileController(service));
	}

	@Test
	void getReturnsTheProfile() throws Exception {
		when(service.get()).thenReturn(RESPONSE);

		mockMvc.perform(get(PATH))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.heightCm").value(175.5))
				.andExpect(jsonPath("$.birthDate").value("1990-05-20"))
				.andExpect(jsonPath("$.sex").value("MALE"))
				.andExpect(jsonPath("$.activityLevel").value("LIGHT_MOVEMENT"))
				.andExpect(jsonPath("$.machines[0]").value("INBODY"))
				.andExpect(jsonPath("$.skinfoldMethods[0]").value("JACKSON_POLLOCK_3"))
				.andExpect(jsonPath("$.tapeMeasures").value(true))
				.andExpect(jsonPath("$.version").value(2));
	}

	@Test
	void getWithoutAProfileIs404() throws Exception {
		when(service.get()).thenThrow(new ResourceNotFoundException("Profile", UUID.randomUUID()));

		mockMvc.perform(get(PATH))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("profile.notFound"));
	}

	@Test
	void createReturns201() throws Exception {
		when(service.create(new ProfileCreateRequest(HEIGHT, BIRTH_DATE, Sex.MALE, ActivityLevel.LIGHT_MOVEMENT,
				Set.of(Machine.INBODY), Set.of(SkinfoldMethod.JACKSON_POLLOCK_3), true)))
				.thenReturn(RESPONSE);

		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("""
				{"heightCm": 175.5, "birthDate": "1990-05-20", "sex": "MALE", "activityLevel": "LIGHT_MOVEMENT",
				 "machines": ["INBODY"], "skinfoldMethods": ["JACKSON_POLLOCK_3"], "tapeMeasures": true}
				"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.heightCm").value(175.5));
	}

	@Test
	void updateReturnsTheProfile() throws Exception {
		when(service.update(any(ProfileUpdateRequest.class))).thenReturn(RESPONSE);

		mockMvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content("""
				{"heightCm": 100, "birthDate": "1990-05-20", "sex": "MALE", "activityLevel": "LIGHT_MOVEMENT",
				 "machines": [], "skinfoldMethods": [], "tapeMeasures": false, "version": 1}
				"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.version").value(2));
	}

	@Test
	void anInvalidBodyIs400WithTheErrorOfEachField() throws Exception {
		mockMvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"heightCm\": 99.9}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.validation"))
				.andExpect(jsonPath("$.errors.heightCm.code").value("DecimalMin"))
				.andExpect(jsonPath("$.errors.birthDate.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.sex.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.activityLevel.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.machines.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.skinfoldMethods.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.tapeMeasures.code").value("NotNull"))
				.andExpect(jsonPath("$.errors.version.code").value("NotNull"));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"heightCm\": 250.1}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.heightCm.code").value("DecimalMax"));
		mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"sex\": \"OTHER\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("request.invalid"));
		verifyNoInteractions(service);
	}
}
