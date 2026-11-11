package com.dbmsproject.airline_reservation_system.service;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoPaymentResult;
import com.dbmsproject.airline_reservation_system.dto.DtoPaymentUI;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationSummary;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationUI;
import com.dbmsproject.airline_reservation_system.entities.Reservation;

// Booking, payment, My Trips and cancellation. Every method takes the user id from the token.
public interface IReservationService {

	DtoReservation create(Long userId, DtoReservationUI request);

	List<DtoReservationSummary> list(Long userId, String tab);

	DtoReservation get(Long userId, String pnr);

	DtoPaymentResult pay(Long userId, String pnr, DtoPaymentUI request);

	DtoReservation cancel(Long userId, String pnr);

	/** Cancels unpaid bookings whose seat hold has run out and frees their seats. */
	void expireHolds();

	/**
	 * Cancels the whole booking: tickets cancelled, seats freed, successful payments refunded when
	 * {@code refund} is true. Also used by the admin flight cancellation.
	 */
	void cancelReservation(Reservation reservation, boolean refund);
}
