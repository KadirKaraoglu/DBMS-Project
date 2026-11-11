package com.dbmsproject.airline_reservation_system.service;

import com.dbmsproject.airline_reservation_system.entities.EmailType;
import com.dbmsproject.airline_reservation_system.entities.Reservation;

public interface IEmailService {

	/**
	 * Records the email as QUEUED in the current transaction. It is sent in the background only after
	 * the transaction commits, so a rolled-back booking never sends an email and a failed email never
	 * breaks the booking.
	 */
	void queue(Reservation reservation, EmailType type);
}
