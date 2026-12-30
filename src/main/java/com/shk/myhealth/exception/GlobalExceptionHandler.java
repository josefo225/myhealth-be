package com.shk.myhealth.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.shk.myhealth.config.RequestLoggingFilter;

/**
 * Maps exceptions to RFC 9457 Problem Details.
 * <p>
 * Every response has an English {@code detail}, a stable {@code code}, so the frontend can show
 * it in the user's language, and the {@code requestId}.
 * <p>
 * Logging: the error code goes to the access log line ({@link RequestLoggingFilter}), and
 * unexpected errors are logged at ERROR. The whole Problem Details of a 4xx is logged at DEBUG,
 * which is enabled only locally.
 * <p>
 * Extends {@link ResponseEntityExceptionHandler}, so Spring MVC's own exceptions (unknown path,
 * malformed body, etc.) are also Problem Details.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	/**
	 * No valid access token (missing, malformed, expired, or issued for another application).
	 * Spring Security sends it here (SecurityConfig); the reason is not exposed.
	 */
	@ExceptionHandler(AuthenticationException.class)
	ProblemDetail handleUnauthenticated(AuthenticationException ex) {
		return problem(HttpStatus.UNAUTHORIZED, "A valid access token is required.", "auth.unauthenticated");
	}

	/** A valid token without the role the endpoint needs. */
	@ExceptionHandler(AccessDeniedException.class)
	ProblemDetail handleForbidden(AccessDeniedException ex) {
		return problem(HttpStatus.FORBIDDEN, "You do not have permission to do this.", "auth.forbidden");
	}

	/**
	 * Anything unexpected: logged, and answered without internal details. Also when a token can't
	 * be checked because gatekeeper can't be reached: not a 401, since the token may be fine.
	 */
	@ExceptionHandler({ Exception.class, AuthenticationServiceException.class })
	ProblemDetail handleUnexpected(Exception ex) {
		log.error("Unexpected error", ex);
		return problem(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.", "server.error");
	}

	/**
	 * Gives Spring MVC's own errors (unknown path, method not allowed, malformed JSON, etc.) a
	 * code. Some of them arrive without a body; their Problem Details is then taken from the
	 * exception. The 5xx ones (e.g. a response that can't be written as JSON) are also logged.
	 */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		if (statusCode.is5xxServerError()) {
			log.error("Unexpected error", ex);
		}
		if (body == null && ex instanceof ErrorResponse errorResponse) {
			body = errorResponse.getBody();
		}
		if (body instanceof ProblemDetail problem) {
			problem.setProperty("code", statusCode.is5xxServerError() ? "server.error" : "request.invalid");
			addRequestInfo(problem);
		}
		return super.handleExceptionInternal(ex, body, headers, statusCode, request);
	}

	private static ProblemDetail problem(HttpStatus status, String detail, String code) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		problem.setProperty("code", code);
		return addRequestInfo(problem);
	}

	/**
	 * Adds the request id, leaves the code for the access log line, and logs the whole problem
	 * of a 4xx at DEBUG (it can contain user data, so DEBUG is only enabled locally).
	 */
	private static ProblemDetail addRequestInfo(ProblemDetail problem) {
		String requestId = MDC.get(RequestLoggingFilter.REQUEST_ID_MDC_KEY);
		if (requestId != null) {
			problem.setProperty("requestId", requestId);
		}
		RequestAttributes request = RequestContextHolder.getRequestAttributes();
		if (request != null) {
			request.setAttribute(RequestLoggingFilter.ERROR_CODE_ATTRIBUTE, problem.getProperties().get("code"),
					RequestAttributes.SCOPE_REQUEST);
		}
		if (problem.getStatus() < 500) {
			log.debug("Error {}: {} {}", problem.getStatus(), problem.getDetail(), problem.getProperties());
		}
		return problem;
	}
}
