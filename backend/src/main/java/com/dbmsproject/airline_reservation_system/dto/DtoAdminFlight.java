package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.dbmsproject.airline_reservation_system.entities.DutyRole;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;

// GET /admin/flights/{flightNo}/{depDate}: also the answer of create, edit and status change
public record DtoAdminFlight(String flightNo, LocalDate depDate, String from, String to, int distanceMiles,
		LocalDateTime departureTime, LocalDateTime arrivalTime, FlightStatus status, Aircraft aircraft,
		List<Cabin> cabins, List<Crew> crew, List<String> boardingBlockers, List<ManifestRow> manifest) {

	public record Aircraft(String regNo, String typeCode, String model) {
	}

	// fare is null when the cabin is not sold on this flight
	public record Cabin(String cabinCode, String cabinName, BigDecimal fare, long seatsSold, long seatsTotal) {
	}

	public record Crew(Long employeeId, String firstName, String lastName, DutyRole dutyRole) {
	}

	public record ManifestRow(String seat, String firstName, String lastName, String cabinCode, String pnr,
			String ticketNo, TicketStatus status, long bags) {
	}
}
