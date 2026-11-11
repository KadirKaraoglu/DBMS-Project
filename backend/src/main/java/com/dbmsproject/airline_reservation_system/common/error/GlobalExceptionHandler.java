package com.dbmsproject.airline_reservation_system.common.error;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Turns every exception into the API.md error format, so the frontend handles one shape only. */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ApiError> handleApi(ApiException ex) {
		return body(ApiError.of(ex.getStatus().value(), ex.getCode(), ex.getMessage()));
	}

	/** A service check that belongs to one form field, for example a wrong current password. */
	@ExceptionHandler(FieldException.class)
	ResponseEntity<ApiError> handleField(FieldException ex) {
		return body(new ApiError(400, "VALIDATION_FAILED", "Some fields are not valid.",
				List.of(new ApiError.FieldMessage(ex.getField(), ex.getMessage()))));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
		List<ApiError.FieldMessage> fields = ex.getBindingResult().getFieldErrors().stream()
				.map(f -> new ApiError.FieldMessage(f.getField(), f.getDefaultMessage()))
				.toList();
		return body(new ApiError(400, "VALIDATION_FAILED", "Some fields are not valid.", fields));
	}

	@ExceptionHandler({ HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
			MethodArgumentTypeMismatchException.class })
	ResponseEntity<ApiError> handleBadInput(Exception ex) {
		return body(ApiError.of(400, "VALIDATION_FAILED", "The request is not valid. Check the values and try again."));
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ApiError> handleForbidden(AccessDeniedException ex) {
		return body(ApiError.of(403, "FORBIDDEN", "You do not have access to this page."));
	}

	@ExceptionHandler({ NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class })
	ResponseEntity<ApiError> handleNoRoute(Exception ex) {
		return body(ApiError.of(404, "NOT_FOUND", "This address does not exist."));
	}

	/** A foreign key or unique key stopped a write that the service did not check first. */
	@ExceptionHandler(DataIntegrityViolationException.class)
	ResponseEntity<ApiError> handleIntegrity(DataIntegrityViolationException ex) {
		log.warn("Integrity violation: {}", ex.getMostSpecificCause().getMessage());
		return body(ApiError.of(409, "IN_USE", "This change conflicts with other records. Refresh and try again."));
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiError> handleUnexpected(Exception ex) {
		log.error("Unexpected error", ex);
		return body(ApiError.of(500, "INTERNAL_ERROR", "Something went wrong on our side. Please try again."));
	}

	private static ResponseEntity<ApiError> body(ApiError error) {
		return ResponseEntity.status(HttpStatus.valueOf(error.status())).body(error);
	}
}
