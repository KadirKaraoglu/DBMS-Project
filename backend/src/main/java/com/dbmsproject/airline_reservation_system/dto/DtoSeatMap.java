package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;
import java.util.List;

// The seat map of a flight's aircraft, row by row
public record DtoSeatMap(String flightNo, LocalDate depDate, String aircraftType, String aircraftModel,
		List<Cabin> cabins, List<Seat> seats) {

	public record Cabin(String cabinCode, String cabinName) {
	}

	public record Seat(int row, String letter, String cabinCode, boolean available) {
	}
}
