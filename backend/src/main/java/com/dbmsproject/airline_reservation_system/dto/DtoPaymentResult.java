package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.dbmsproject.airline_reservation_system.entities.PaymentMethod;
import com.dbmsproject.airline_reservation_system.entities.PaymentStatus;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;

// Answer of POST /reservations/{pnr}/payments
public record DtoPaymentResult(Long paymentId, BigDecimal amount, PaymentMethod method, PaymentStatus status,
		LocalDateTime attemptedAt, ReservationStatus reservationStatus) {
}
