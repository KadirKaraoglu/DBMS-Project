package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

// POST /admin/flights and PUT /admin/flights/{flightNo}/{depDate}. On PUT flightNo and depDate come from the path.
public record DtoAdminFlightUI(
		String flightNo,
		LocalDate depDate,
		@NotNull(message = "Enter the departure time.") LocalDateTime departureTime,
		@NotNull(message = "Enter the arrival time.") LocalDateTime arrivalTime,
		@NotBlank(message = "Choose the aircraft.") String regNo,
		@NotEmpty(message = "Enter a fare for at least one cabin.") @Valid List<FareUI> fares) {

	public record FareUI(
			@NotBlank(message = "Choose the cabin.") String cabinCode,
			@NotNull(message = "Enter the fare.") @DecimalMin(value = "0.00", message = "The fare cannot be negative.")
			@Digits(integer = 8, fraction = 2, message = "Enter the fare in dollars with at most 2 decimals.") BigDecimal fare) {
	}
}
