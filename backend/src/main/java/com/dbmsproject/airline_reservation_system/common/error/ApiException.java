package com.dbmsproject.airline_reservation_system.common.error;

import org.springframework.http.HttpStatus;

/**
 * Base for every error a service raises on purpose. The handler turns it into an {@link ApiError}
 * with this status, code and message.
 */
public class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final String code;

	public ApiException(HttpStatus status, String code, String message) {
		super(message);
		this.status = status;
		this.code = code;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
	}

	/** 409: a business rule stopped the request, for example {@code SEAT_TAKEN}. */
	public static ApiException conflict(String code, String message) {
		return new ApiException(HttpStatus.CONFLICT, code, message);
	}

	/** 404: the record does not exist, or it belongs to someone else. */
	public static ApiException notFound(String message) {
		return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
	}

	/** 400 with a single message, for checks that are not tied to one form field. */
	public static ApiException badRequest(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
	}

	/** 401: not signed in, or the credentials are wrong. */
	public static ApiException unauthorized(String message) {
		return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", message);
	}
}
