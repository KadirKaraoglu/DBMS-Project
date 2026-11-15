package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDateTime;

import com.dbmsproject.airline_reservation_system.entities.FlightStatus;

import jakarta.validation.constraints.NotNull;

// POST /admin/flights/{flightNo}/{depDate}/status. The times are only for DELAYED.
public record DtoFlightStatusUI(
		@NotNull(message = "Choose the new status.") FlightStatus status,
		LocalDateTime departureTime,
		LocalDateTime arrivalTime) {
}
