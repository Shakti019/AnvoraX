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
		super(message);
		this.status = status;
		this.code = code;
	}
}
