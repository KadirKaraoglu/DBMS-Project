package com.dbmsproject.airline_reservation_system.common.error;

/** 400 VALIDATION_FAILED for one field that only the service can check; shown under that field. */
public class FieldException extends RuntimeException {

	private final String field;

	public FieldException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}
}
