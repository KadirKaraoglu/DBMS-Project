package com.dbmsproject.airline_reservation_system.entities;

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

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "email_notification")
public class EmailNotification {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "notification_id")
	private Long notificationId;

	@Enumerated(EnumType.STRING)
	@Column(name = "email_type")
	private EmailType emailType;

	@Enumerated(EnumType.STRING)
	@Column(name = "delivery_status")
	private DeliveryStatus deliveryStatus = DeliveryStatus.QUEUED;

	@Column(name = "sent_at")
	private LocalDateTime sentAt;

	@Column(name = "recipient_email")
	private String recipientEmail;

	// Sent for
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "pnr")
	private Reservation reservation;
}
