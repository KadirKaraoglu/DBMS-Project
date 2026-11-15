package com.dbmsproject.airline_reservation_system.service;

import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatUI;

// Check-in and seat change of one ticket. Every method takes the user id from the token.
public interface ITicketService {

	DtoReservation.Ticket checkIn(Long userId, String ticketNo);

	DtoReservation.Ticket changeSeat(Long userId, String ticketNo, DtoSeatUI request);
}
