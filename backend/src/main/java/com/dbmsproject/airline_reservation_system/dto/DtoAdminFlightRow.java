package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.dbmsproject.airline_reservation_system.entities.FlightStatus;

// One row of GET /admin/flights and of todayFlights on the dashboard
public record DtoAdminFlightRow(String flightNo, LocalDate depDate, String from, String to, LocalDateTime departureTime,
		FlightStatus status, long seatsSold, long seatsTotal, int loadPercent) {
}
