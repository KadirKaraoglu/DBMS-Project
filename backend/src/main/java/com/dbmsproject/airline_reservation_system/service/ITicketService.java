package com.dbmsproject.airline_reservation_system.service;

import com.dbmsproject.airline_reservation_system.dto.DtoBagUI;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatUI;

// Check-in, seat change and bags of one ticket. Every method takes the user id from the token.
public interface ITicketService {

	DtoReservation.Ticket checkIn(Long userId, String ticketNo);

	DtoReservation.Ticket changeSeat(Long userId, String ticketNo, DtoSeatUI request);

	DtoReservation.Bag addBag(Long userId, String ticketNo, DtoBagUI request);

	void removeBag(Long userId, String ticketNo, String tagNo);
}
