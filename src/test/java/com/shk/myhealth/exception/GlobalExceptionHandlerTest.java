package com.shk.myhealth.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.request.ServletWebRequest;

import com.shk.myhealth.config.RequestLoggingFilter;

/** The complete responses (401, 403, 404 and 500) are checked in SecurityConfigTest. */
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

	private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

	@AfterEach
	void clearRequestContext() {
		RequestContextHolder.resetRequestAttributes();
	}

	@Test
	void unexpectedErrorReturns500WithoutInternalDetails() {
		ProblemDetail problem = handler.handleUnexpected(new IllegalStateException("internal secret"));

		assertThat(problem.getStatus()).isEqualTo(500);
		assertThat(problem.getDetail()).isEqualTo("An unexpected error occurred.");
		assertThat(problem.getProperties()).containsEntry("code", "server.error");
	}

	@Test
	void springMvc500IsLoggedWithItsCause(CapturedOutput output) throws Exception {
		ResponseEntity<Object> response = handler.handleException(new HttpMessageNotWritableException("the cause"),
				new ServletWebRequest(new MockHttpServletRequest()));

		assertThat(response.getStatusCode().value()).isEqualTo(500);
		assertThat(output).contains("Unexpected error", "the cause");
	}

	@Test
	void errorCodeIsLeftForTheAccessLog() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

		handler.handleUnauthenticated(new BadCredentialsException("the reason"));

		assertThat(request.getAttribute(RequestLoggingFilter.ERROR_CODE_ATTRIBUTE)).isEqualTo("auth.unauthenticated");
	}
}
