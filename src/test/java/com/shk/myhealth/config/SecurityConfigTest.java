package com.shk.myhealth.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoderInitializationException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.shk.myhealth.controller.ProfileController;
import com.shk.myhealth.service.ProfileService;

/**
 * Who can call the API. The decoder is mocked (Spring Boot's own checks the signature,
 * {@code iss}, {@code aud} and {@code exp}); the roles converter is real. The path doesn't
 * exist, so a 404 means that the request got past the security.
 */
@WebMvcTest(controllers = ProfileController.class, properties = "myhealth.cors.allowed-origins=http://localhost:5175")
@Import({ SecurityConfig.class, CorsConfig.class })
class SecurityConfigTest {

	private static final String PATH = "/api/v1/unknown";
	private static final String ORIGIN = "http://localhost:5175";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	@MockitoBean
	private ProfileService profileService;

	/** Without this setting, the tokens gatekeeper issues for other apps would be accepted. */
	@Test
	void onlyTokensForMyhealthAreAccepted(
			@Value("${spring.security.oauth2.resourceserver.jwt.audiences:}") List<String> audiences) {
		assertThat(audiences).containsExactly("myhealth");
	}

	@Test
	void withoutATokenIs401() throws Exception {
		mockMvc.perform(get(PATH))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")))
				.andExpect(jsonPath("$.code").value("auth.unauthenticated"))
				.andExpect(jsonPath("$.requestId").isNotEmpty());
	}

	@Test
	void anInvalidTokenIs401WithoutTheReason() throws Exception {
		when(jwtDecoder.decode("bad")).thenThrow(new BadJwtException("the reason"));

		mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer bad"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("auth.unauthenticated"))
				.andExpect(jsonPath("$.detail").value("A valid access token is required."));
	}

	@Test
	void whenGatekeeperCannotBeReachedIs500NotA401() throws Exception {
		// On the first token (reading gatekeeper's settings), and later (reading its keys).
		when(jwtDecoder.decode("token")).thenThrow(
				new JwtDecoderInitializationException("connection refused", new RuntimeException()),
				new JwtException("connection refused"));

		for (int i = 0; i < 2; i++) {
			mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer token"))
					.andExpect(status().isInternalServerError())
					.andExpect(jsonPath("$.code").value("server.error"))
					.andExpect(jsonPath("$.requestId").isNotEmpty());
		}
	}

	@Test
	void aTokenWithoutTheUserRoleIs403() throws Exception {
		tokenWithRoles(List.of("OTHER"));

		mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer token"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("auth.forbidden"));
	}

	@Test
	void aTokenWithTheUserRoleIsAccepted() throws Exception {
		tokenWithRoles(List.of("USER"));

		mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer token"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("request.invalid"))
				.andExpect(jsonPath("$.requestId").isNotEmpty());
	}

	@Test
	void writesNeedNoCsrfToken() throws Exception {
		tokenWithRoles(List.of("USER"));

		mockMvc.perform(post(PATH).header(HttpHeaders.AUTHORIZATION, "Bearer token"))
				.andExpect(status().isNotFound());
	}

	@Test
	void pathsOutsideTheApiAreClosedToo() throws Exception {
		mockMvc.perform(get("/anything")).andExpect(status().isUnauthorized());
	}

	@Test
	void thePreflightNeedsNoTokenAndErrorsCarryTheCorsHeaders() throws Exception {
		mockMvc.perform(options(PATH)
				.header(HttpHeaders.ORIGIN, ORIGIN)
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "Authorization"));
		// Without them the browser would hide the 401 from the frontend.
		mockMvc.perform(get(PATH).header(HttpHeaders.ORIGIN, ORIGIN))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN));
	}

	private void tokenWithRoles(List<String> roles) {
		when(jwtDecoder.decode("token")).thenReturn(Jwt.withTokenValue("token")
				.header("alg", "RS256")
				.subject(UUID.randomUUID().toString())
				.claim("roles", roles)
				.build());
	}
}
