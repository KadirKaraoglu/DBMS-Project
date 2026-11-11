package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.dbmsproject.airline_reservation_system.entities.FlightStatus;

// One row of the search result list
public record DtoFlightOption(String flightNo, LocalDate depDate, String from, String to,
		LocalDateTime departureTime, LocalDateTime arrivalTime, FlightStatus status, String aircraftModel,
		List<Cabin> cabins) {

	public record Cabin(String cabinCode, String cabinName, BigDecimal fare, long seatsLeft, boolean soldOut) {
	}
}
