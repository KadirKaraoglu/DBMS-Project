package com.dbmsproject.airline_reservation_system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

// POST and PUT /admin/routes. On PUT the flight number comes from the path and cannot change.
public record DtoRouteUI(
		@Pattern(regexp = "[A-Za-z]{2}[0-9]{1,4}", message = "Use 2 letters and up to 4 digits, for example SH233.") String flightNo,
		@NotNull(message = "Choose the departure airport.") @Pattern(regexp = "[A-Za-z]{3}", message = "Choose the departure airport.") String from,
		@NotNull(message = "Choose the arrival airport.") @Pattern(regexp = "[A-Za-z]{3}", message = "Choose the arrival airport.") String to,
		@NotNull(message = "Enter the distance.") @Min(value = 1, message = "The distance must be at least 1 mile.")
		@Max(value = 20000, message = "The distance is too long.") Integer distanceMiles) {
}
