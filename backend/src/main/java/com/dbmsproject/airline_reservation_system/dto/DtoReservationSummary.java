package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.entities.TripType;

// One row of My Trips
public record DtoReservationSummary(String pnr, ReservationStatus status, TripType tripType, String from, String to,
		LocalDateTime firstDeparture, LocalDateTime lastDeparture, int passengerCount, LocalDateTime holdExpiresAt,
		boolean checkInOpen, LocalDateTime checkInOpensAt, Integer milesEarned, BigDecimal refundedAmount) {
}
