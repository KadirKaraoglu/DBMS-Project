package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.dbmsproject.airline_reservation_system.entities.BagType;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.entities.TripType;

// GET /reservations/{pnr}: the whole booking. Also the answer of create and cancel.
public record DtoReservation(String pnr, ReservationStatus status, TripType tripType, LocalDateTime createdAt,
		LocalDateTime holdExpiresAt, LocalDateTime cancellableUntil, boolean canCancel, Totals totals,
		List<Flight> flights, List<Passenger> passengers, List<DtoPayment> payments) {

	public record Totals(BigDecimal tickets, BigDecimal extras, BigDecimal total, int extrasDiscountPercent) {
	}

	public record Flight(String flightNo, LocalDate depDate, String from, String to, LocalDateTime departureTime,
			LocalDateTime arrivalTime, FlightStatus status, LocalDateTime checkInOpensAt,
			LocalDateTime checkInClosesAt, boolean checkInOpen) {
	}

	public record Passenger(Long passengerId, String firstName, String lastName, List<Ticket> tickets) {
	}

	// seat, cabinCode and cabinName are null on cancelled tickets (the seat is released)
	public record Ticket(String ticketNo, String flightNo, LocalDate depDate, SeatRef seat, String cabinCode,
			String cabinName, TicketStatus status, BigDecimal pricePaid, LocalDateTime checkInTime,
			List<Extra> extras, List<Bag> bags, int bagAllowance) {
	}

	public record SeatRef(int row, String letter) {
	}

	public record Extra(String serviceCode, String name, int quantity, BigDecimal pricePaid) {
	}

	public record Bag(String tagNo, BagType bagType, BigDecimal weightKg) {
	}
}
