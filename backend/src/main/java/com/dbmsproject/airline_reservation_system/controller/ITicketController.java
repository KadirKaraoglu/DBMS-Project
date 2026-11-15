package com.dbmsproject.airline_reservation_system.controller;

import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatUI;

public interface ITicketController {

	DtoReservation.Ticket checkIn(Long userId, String ticketNo);

	DtoReservation.Ticket changeSeat(Long userId, String ticketNo, DtoSeatUI request);
}
