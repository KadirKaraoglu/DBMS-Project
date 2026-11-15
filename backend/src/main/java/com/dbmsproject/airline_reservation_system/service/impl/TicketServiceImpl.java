package com.dbmsproject.airline_reservation_system.service.impl;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatUI;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.entities.Seat;
import com.dbmsproject.airline_reservation_system.entities.SeatId;
import com.dbmsproject.airline_reservation_system.entities.Ticket;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.repository.ISeatRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketRepository;
import com.dbmsproject.airline_reservation_system.service.ITicketService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

@Service
public class TicketServiceImpl implements ITicketService {

	private final ITicketRepository ticketRepository;
	private final ISeatRepository seatRepository;
	private final ReservationViewBuilder viewBuilder;
	private final EntityManager entityManager;
	private final Clock clock;

	@Autowired
	public TicketServiceImpl(ITicketRepository ticketRepository, ISeatRepository seatRepository,
			ReservationViewBuilder viewBuilder, EntityManager entityManager, Clock clock) {
		this.ticketRepository = ticketRepository;
		this.seatRepository = seatRepository;
		this.viewBuilder = viewBuilder;
		this.entityManager = entityManager;
		this.clock = clock;
	}

	@Override
	@Transactional
	public DtoReservation.Ticket checkIn(Long userId, String ticketNo) {
		Ticket ticket = loadOwn(userId, ticketNo);
		checkWindow(ticket);

		// A second click on Check in changes nothing and keeps the first check-in time
		if (ticket.getStatus() == TicketStatus.ISSUED) {
			ticket.setStatus(TicketStatus.CHECKED_IN);
			ticket.setCheckInTime(TimeConfig.now(clock));
		}
		return view(ticket);
	}

	@Override
	@Transactional
	public DtoReservation.Ticket changeSeat(Long userId, String ticketNo, DtoSeatUI request) {
		Ticket ticket = loadOwn(userId, ticketNo);
		checkWindow(ticket);

		Flight flight = ticket.getFlight();
		String flightName = Formats.flightNo(flight.getId().getFlightNo());
		String letter = request.letter().toUpperCase(Locale.ROOT);
		String seatName = request.row() + letter;

		// The seat must exist on this flight's aircraft type (the schema does not check it)
		SeatId seatId = new SeatId(flight.getAircraft().getAircraftType().getTypeCode(), request.row(), letter);
		Optional<Seat> found = seatRepository.findById(seatId);
		if (found.isEmpty()) {
			throw ApiException.notFound("Seat " + seatName + " does not exist on " + flightName + ".");
		}
		Seat newSeat = found.get();
		Seat oldSeat = ticket.getSeat();

		if (newSeat.getId().equals(oldSeat.getId())) {
			return view(ticket);
		}
		// The cabin was paid for at booking, so the seat can only move inside it
		if (!newSeat.getCabinClass().getCabinCode().equals(oldSeat.getCabinClass().getCabinCode())) {
			throw ApiException.conflict("DIFFERENT_CABIN", "Seat " + seatName + " is in "
					+ newSeat.getCabinClass().getName() + ". You can only move within " + oldSeat.getCabinClass().getName() + ".");
		}
		if (ticketRepository.isSeatTaken(flight.getId().getFlightNo(), flight.getId().getDepDate(), request.row(),
				letter, TicketStatus.CANCELLED)) {
			throw seatTaken(seatName, flightName);
		}

		ticket.setSeat(newSeat);
		// The check above and this update are not atomic: if someone takes the seat in between,
		// uk_ticket_seat stops the update and the user gets the same SEAT_TAKEN error
		try {
			entityManager.flush();
		} catch (PersistenceException ex) {
			if (String.valueOf(ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage())
					.contains("uk_ticket_seat")) {
				throw seatTaken(seatName, flightName);
			}
			throw ex;
		}
		return view(ticket);
	}

	// ------------------------------------------------------------------

	/** Another user's ticket answers 404, exactly like a ticket that does not exist. */
	private Ticket loadOwn(Long userId, String ticketNo) {
		Optional<Ticket> optional = ticketRepository.findOwnForUpdate(ticketNo, userId);
		if (optional.isEmpty()) {
			throw ApiException.notFound("Ticket " + ticketNo + " was not found.");
		}
		return optional.get();
	}

	/**
	 * Check-in and seat change share the same rules: an active ticket of a paid booking, inside the
	 * window that opens 24 hours and closes 1 hour before departure (both from AppProperties).
	 */
	private void checkWindow(Ticket ticket) {
		Reservation reservation = ticket.getPassengerReservation().getReservation();
		boolean activeTicket = ticket.getStatus() == TicketStatus.ISSUED || ticket.getStatus() == TicketStatus.CHECKED_IN;
		if (!activeTicket || reservation.getStatus() != ReservationStatus.CONFIRMED) {
			throw ApiException.conflict("TICKET_NOT_ACTIVE", reservation.getStatus() == ReservationStatus.PENDING
					? "Pay for booking " + reservation.getPnr() + " before checking in."
					: "Ticket " + ticket.getTicketNo() + " can no longer be checked in.");
		}

		Flight flight = ticket.getFlight();
		String flightName = Formats.flightNo(flight.getId().getFlightNo());
		LocalDateTime now = TimeConfig.now(clock);
		LocalDateTime opensAt = viewBuilder.checkInOpensAt(flight);
		if (now.isBefore(opensAt)) {
			throw ApiException.conflict("CHECK_IN_NOT_OPEN", "Check-in for " + flightName + " opens on "
					+ Formats.dateTime(opensAt) + ".");
		}
		// After the window, or the flight has departed or was cancelled
		if (!viewBuilder.isCheckInOpen(reservation, flight, now)) {
			throw ApiException.conflict("CHECK_IN_CLOSED", "Check-in for " + flightName + " is closed.");
		}
	}

	/** The ticket in the same shape as in GET /reservations/{pnr}, with extras, bags and allowance. */
	private DtoReservation.Ticket view(Ticket ticket) {
		DtoReservation detail = viewBuilder.buildDetail(ticket.getPassengerReservation().getReservation());
		for (DtoReservation.Passenger p : detail.passengers()) {
			for (DtoReservation.Ticket t : p.tickets()) {
				if (t.ticketNo().equals(ticket.getTicketNo())) {
					return t;
				}
			}
		}
		throw new IllegalStateException("Ticket " + ticket.getTicketNo() + " is missing from its booking");
	}

	private static ApiException seatTaken(String seatName, String flightName) {
		return ApiException.conflict("SEAT_TAKEN",
				"Seat " + seatName + " on " + flightName + " was just taken. Please pick another one.");
	}
}
