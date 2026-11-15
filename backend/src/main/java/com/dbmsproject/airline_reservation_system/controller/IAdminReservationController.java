package com.dbmsproject.airline_reservation_system.controller;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoAdminDashboard;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminEmail;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminReservationRow;
import com.dbmsproject.airline_reservation_system.entities.DeliveryStatus;

public interface IAdminReservationController {

	DtoAdminDashboard dashboard();

	List<DtoAdminReservationRow> search(String query);

	DtoAdminReservation get(String pnr);

	DtoAdminReservation cancel(String pnr);

	List<DtoAdminEmail> emails(DeliveryStatus status);
}
