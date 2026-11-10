package com.dbmsproject.airline_reservation_system.entities;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// One row per payment attempt (simulated payment, no card data)
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "payment")
public class Payment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "payment_id")
	private Long paymentId;

	@Column(name = "amount")
	private BigDecimal amount;

	@Enumerated(EnumType.STRING)
	@Column(name = "method")
	private PaymentMethod method = PaymentMethod.CARD;

	@Enumerated(EnumType.STRING)
	@Column(name = "status")
	private PaymentStatus status = PaymentStatus.PENDING;

	// Time of the attempt, also for failed ones (attemptedAt in the API)
	@Column(name = "paid_at")
	private LocalDateTime paidAt;

	// Pays for
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "pnr")
	private Reservation reservation;
}
