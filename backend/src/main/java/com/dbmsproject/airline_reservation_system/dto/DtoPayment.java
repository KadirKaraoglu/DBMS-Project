package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.dbmsproject.airline_reservation_system.entities.Payment;
import com.dbmsproject.airline_reservation_system.entities.PaymentMethod;
import com.dbmsproject.airline_reservation_system.entities.PaymentStatus;

// One payment attempt; attemptedAt is the paid_at column (also set for failed attempts)
public record DtoPayment(Long paymentId, BigDecimal amount, PaymentMethod method, PaymentStatus status,
		LocalDateTime attemptedAt) {

	public static DtoPayment of(Payment p) {
		return new DtoPayment(p.getPaymentId(), p.getAmount(), p.getMethod(), p.getStatus(), p.getPaidAt());
	}
}
