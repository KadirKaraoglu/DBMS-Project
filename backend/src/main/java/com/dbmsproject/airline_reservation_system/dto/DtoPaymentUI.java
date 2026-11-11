package com.dbmsproject.airline_reservation_system.dto;

import jakarta.validation.constraints.NotNull;

// The simulated payment page: no card details, only which button was pressed
public record DtoPaymentUI(@NotNull(message = "Choose Pay or Simulate failure.") Outcome outcome) {

	public enum Outcome {
		SUCCESS,
		FAILURE
	}
}
