package com.dbmsproject.airline_reservation_system.controller.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.ITicketController;
import com.dbmsproject.airline_reservation_system.dto.DtoBagUI;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatUI;
import com.dbmsproject.airline_reservation_system.service.ITicketService;

import jakarta.validation.Valid;

// Signed-in users only; a customer only ever reaches the tickets of their own bookings
@RestController
@RequestMapping("/api/tickets")
public class TicketControllerImpl implements ITicketController {

	private final ITicketService ticketService;

	@Autowired
	public TicketControllerImpl(ITicketService ticketService) {
		this.ticketService = ticketService;
	}

	@Override
	@PostMapping("/{ticketNo}/check-in")
	public DtoReservation.Ticket checkIn(@AuthenticationPrincipal Long userId, @PathVariable String ticketNo) {
		return ticketService.checkIn(userId, ticketNo);
	}

	@Override
	@PutMapping("/{ticketNo}/seat")
	public DtoReservation.Ticket changeSeat(@AuthenticationPrincipal Long userId, @PathVariable String ticketNo,
			@Valid @RequestBody DtoSeatUI request) {
		return ticketService.changeSeat(userId, ticketNo, request);
	}

	@Override
	@PostMapping("/{ticketNo}/bags")
	@ResponseStatus(HttpStatus.CREATED)
	public DtoReservation.Bag addBag(@AuthenticationPrincipal Long userId, @PathVariable String ticketNo,
			@Valid @RequestBody DtoBagUI request) {
		return ticketService.addBag(userId, ticketNo, request);
	}

	@Override
	@DeleteMapping("/{ticketNo}/bags/{tagNo}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void removeBag(@AuthenticationPrincipal Long userId, @PathVariable String ticketNo,
			@PathVariable String tagNo) {
		ticketService.removeBag(userId, ticketNo, tagNo);
	}
}
