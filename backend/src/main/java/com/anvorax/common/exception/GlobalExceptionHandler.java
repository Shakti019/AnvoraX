package com.anvorax.common.exception;

import com.anvorax.common.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

	/**
	 * Expected failures are the client's problem and are not logged as incidents —
	 * except when the status says otherwise: a 5xx means something on this side
	 * broke, and it must leave a stack trace behind even though the caller only
	 * ever sees the code and message.
	 */
	@ExceptionHandler(BusinessException.class)
	public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest request) {
		if (ex.getStatus().is5xxServerError()) {
			log.error("{} on {}", ex.getCode(), request.getRequestURI(), ex);
		} else {
			log.debug("{} on {}: {}", ex.getCode(), request.getRequestURI(), ex.getMessage(), ex);
		}
		return ResponseEntity.status(ex.getStatus())
				.body(ErrorResponse.of(ex.getCode(), ex.getMessage(), request.getRequestURI()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new HashMap<>();
		ex.getBindingResult().getFieldErrors()
				.forEach(error -> fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));
		return ResponseEntity.badRequest()
				.body(ErrorResponse.of("VALIDATION_FAILED", "Request validation failed", fieldErrors,
						request.getRequestURI()));
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new HashMap<>();
		ex.getConstraintViolations()
				.forEach(violation -> fieldErrors.putIfAbsent(violation.getPropertyPath().toString(),
						violation.getMessage()));
		return ResponseEntity.badRequest()
				.body(ErrorResponse.of("VALIDATION_FAILED", "Request validation failed", fieldErrors,
						request.getRequestURI()));
	}

	/**
	 * A body the parser cannot read, a path variable of the wrong type and a
	 * missing query parameter are all malformed requests. Left to the catch-all
	 * below they would be answered with 500 INTERNAL_ERROR, telling the caller to
	 * retry something that can never succeed.
	 */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
			HttpServletRequest request) {
		log.debug("Unreadable request body on {}", request.getRequestURI(), ex);
		return ResponseEntity.badRequest()
				.body(ErrorResponse.of("MALFORMED_REQUEST", "Request body could not be read",
						request.getRequestURI()));
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
			HttpServletRequest request) {
		return ResponseEntity.badRequest()
				.body(ErrorResponse.of("INVALID_PARAMETER",
						"Parameter '%s' has an unusable value".formatted(ex.getName()), request.getRequestURI()));
	}

	@ExceptionHandler(MissingServletRequestParameterException.class)
	public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException ex,
			HttpServletRequest request) {
		return ResponseEntity.badRequest()
				.body(ErrorResponse.of("MISSING_PARAMETER",
						"Required parameter '%s' is missing".formatted(ex.getParameterName()),
						request.getRequestURI()));
	}

	/**
	 * The container rejects an oversized upload before any {@code StorageService}
	 * limit is consulted, so the 413 has to be produced here as well.
	 */
	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ErrorResponse> handleUploadTooLarge(MaxUploadSizeExceededException ex,
			HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
				.body(ErrorResponse.of("FILE_TOO_LARGE", "That upload exceeds the maximum accepted size",
						request.getRequestURI()));
	}

	@ExceptionHandler(BadCredentialsException.class)
	public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex, HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
				.body(ErrorResponse.of("BAD_CREDENTIALS", "Invalid email or password", request.getRequestURI()));
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
		return ResponseEntity.status(HttpStatus.FORBIDDEN)
				.body(ErrorResponse.of("ACCESS_DENIED", "You do not have permission to perform this action",
						request.getRequestURI()));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
		log.error("Unhandled exception on {}", request.getRequestURI(), ex);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(ErrorResponse.of("INTERNAL_ERROR", "An unexpected error occurred", request.getRequestURI()));
	}
}
