package com.dbmsproject.airline_reservation_system.service;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoAdminEmail;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminReservationRow;
import com.dbmsproject.airline_reservation_system.entities.DeliveryStatus;

// Admin: every user's bookings, cancellation with refund, and the email log (F9)
public interface IAdminReservationService {

	/** By PNR or part of the account email; without a query, the latest 50. */
	List<DtoAdminReservationRow> search(String query);

	DtoAdminReservation get(String pnr);

	DtoAdminReservation cancel(String pnr);

	List<DtoAdminEmail> emails(DeliveryStatus status);
}
