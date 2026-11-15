package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDateTime;

import com.dbmsproject.airline_reservation_system.entities.DeliveryStatus;
import com.dbmsproject.airline_reservation_system.entities.EmailType;

// GET /admin/emails: one email; sentAt is null until it was sent
public record DtoAdminEmail(Long notificationId, EmailType emailType, DeliveryStatus deliveryStatus,
		String recipientEmail, String pnr, LocalDateTime sentAt) {
}
