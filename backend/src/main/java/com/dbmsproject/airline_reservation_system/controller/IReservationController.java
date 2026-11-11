package com.dbmsproject.airline_reservation_system.controller;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoPaymentResult;
import com.dbmsproject.airline_reservation_system.dto.DtoPaymentUI;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationSummary;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationUI;

public interface IReservationController {

	DtoReservation create(Long userId, DtoReservationUI request);

	List<DtoReservationSummary> list(Long userId, String tab);

	DtoReservation get(Long userId, String pnr);

	DtoPaymentResult pay(Long userId, String pnr, DtoPaymentUI request);

	DtoReservation cancel(Long userId, String pnr);
}
