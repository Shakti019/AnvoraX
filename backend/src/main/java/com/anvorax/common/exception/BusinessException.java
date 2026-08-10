package com.anvorax.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base type for every expected, client-facing failure. Carries the HTTP status
 * and a stable machine-readable code so the frontend can branch on it.
 */
@Getter
public class BusinessException extends RuntimeException {

	private final HttpStatus status;
	private final String code;

	public BusinessException(HttpStatus status, String code, String message) {
		this(status, code, message, null);
	}

	/**
	 * The message reaches the client; the cause never does, but it is what makes
	 * a report of "STORAGE_WRITE_FAILED" diagnosable from the logs.
	 */
	public BusinessException(HttpStatus status, String code, String message, Throwable cause) {
		super(message, cause);
		this.status = status;
		this.code = code;
	}
}
