package com.dbmsproject.airline_reservation_system.common.error;

import java.util.List;

/**
 * The single error body every endpoint returns (see API.md, "Errors").
 * {@code message} is written for the user and can be shown as it is.
 */
public record ApiError(int status, String code, String message, List<FieldMessage> fieldErrors) {

	public record FieldMessage(String field, String message) {
	}

	public static ApiError of(int status, String code, String message) {
		return new ApiError(status, code, message, List.of());
	}
}
