package com.dbmsproject.airline_reservation_system.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.dto.DtoBagUI;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatUI;
import com.dbmsproject.airline_reservation_system.entities.Baggage;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.entities.Seat;
import com.dbmsproject.airline_reservation_system.entities.SeatId;
import com.dbmsproject.airline_reservation_system.entities.Ticket;
import com.dbmsproject.airline_reservation_system.entities.TicketExtraService;
import com.dbmsproject.airline_reservation_system.entities.TicketExtraServiceId;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.repository.IBaggageRepository;
import com.dbmsproject.airline_reservation_system.repository.ISeatRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketExtraServiceRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketRepository;
import com.dbmsproject.airline_reservation_system.service.ITicketService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

@Service
public class TicketServiceImpl implements ITicketService {

	// Same letters as the PNR: no 0, O, 1 or I, which are easy to mix up
	private static final String TAG_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

	private final ITicketRepository ticketRepository;
	private final ISeatRepository seatRepository;
	private final IBaggageRepository baggageRepository;
	private final ITicketExtraServiceRepository extraRepository;
	private final ReservationViewBuilder viewBuilder;
	private final EntityManager entityManager;
	private final AppProperties props;
	private final Clock clock;
	private final SecureRandom random = new SecureRandom();

	@Autowired
	public TicketServiceImpl(ITicketRepository ticketRepository, ISeatRepository seatRepository,
			IBaggageRepository baggageRepository, ITicketExtraServiceRepository extraRepository,
			ReservationViewBuilder viewBuilder, EntityManager entityManager, AppProperties props, Clock clock) {
		this.ticketRepository = ticketRepository;
		this.seatRepository = seatRepository;
		this.baggageRepository = baggageRepository;
		this.extraRepository = extraRepository;
		this.viewBuilder = viewBuilder;
		this.entityManager = entityManager;
		this.props = props;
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

	@Override
	@Transactional
	public DtoReservation.Bag addBag(Long userId, String ticketNo, DtoBagUI request) {
		// The ticket row stays locked, so two bags sent at once cannot both squeeze into the last free place
		Ticket ticket = loadOwn(userId, ticketNo);
		checkBagsEditable(ticket);

		BigDecimal maxKg = BigDecimal.valueOf(props.booking().maxBagKg());
		if (request.weightKg().compareTo(maxKg) > 0) {
			throw ApiException.conflict("BAG_TOO_HEAVY", "A bag can weigh at most " + maxKg.stripTrailingZeros().toPlainString()
					+ " kg. Your bag is " + request.weightKg().stripTrailingZeros().toPlainString() + " kg.");
		}

		// Allowance: the free bags plus one per "Extra checked bag" bought for this ticket
		int extraBags = extraRepository
				.findById(new TicketExtraServiceId(ticket.getTicketNo(), ReservationViewBuilder.EXTRA_BAG_CODE))
				.map(TicketExtraService::getQuantity).orElse(0);
		int allowance = props.booking().freeBags() + extraBags;
		if (baggageRepository.countByTicket_TicketNo(ticket.getTicketNo()) >= allowance) {
			throw ApiException.conflict("BAG_ALLOWANCE_EXCEEDED", "This ticket allows " + allowance
					+ (allowance == 1 ? " bag" : " bags") + ". Extra bags can only be bought when booking.");
		}

		Baggage bag = new Baggage();
		bag.setTagNo(newTagNo());
		bag.setBagType(request.bagType());
		// Two decimals, as the column stores it, so this answer and the booking detail show the same number
		bag.setWeightKg(request.weightKg().setScale(2, RoundingMode.UNNECESSARY));
		bag.setTicket(ticket);
		// The tag is an assigned id: persist, not save() (which would run a merge)
		entityManager.persist(bag);
		return new DtoReservation.Bag(bag.getTagNo(), bag.getBagType(), bag.getWeightKg());
	}

	@Override
	@Transactional
	public void removeBag(Long userId, String ticketNo, String tagNo) {
		Ticket ticket = loadOwn(userId, ticketNo);
		checkBagsEditable(ticket);
		Optional<Baggage> bag = baggageRepository.findByTagNoAndTicket_TicketNo(tagNo.toUpperCase(Locale.ROOT),
				ticket.getTicketNo());
		if (bag.isEmpty()) {
			throw ApiException.notFound("Bag " + tagNo + " was not found on ticket " + ticket.getTicketNo() + ".");
		}
		baggageRepository.delete(bag.get());
	}

	// ------------------------------------------------------------------

	/** Bag tag: "SH" + 8 characters without 0, O, 1 and I, for example SH4K9X2M7Q. */
	private String newTagNo() {
		while (true) {
			StringBuilder sb = new StringBuilder("SH");
			for (int i = 0; i < 8; i++) {
				sb.append(TAG_CHARS.charAt(random.nextInt(TAG_CHARS.length())));
			}
			if (!baggageRepository.existsById(sb.toString())) {
				return sb.toString();
			}
		}
	}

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
		checkOpen(ticket);
	}

	/** Bags: only on a checked-in ticket, and only while the check-in window is still open. */
	private void checkBagsEditable(Ticket ticket) {
		if (ticket.getStatus() == TicketStatus.BOARDED) {
			throw ApiException.conflict("CHECK_IN_CLOSED", "The flight has departed; bags can no longer be changed.");
		}
		if (ticket.getStatus() != TicketStatus.CHECKED_IN) {
			throw ApiException.conflict("NOT_CHECKED_IN", "Check in ticket " + ticket.getTicketNo() + " before adding bags.");
		}
		checkOpen(ticket);
	}

	/** The window itself: CHECK_IN_NOT_OPEN before it opens, CHECK_IN_CLOSED after it closes or the flight left. */
	private void checkOpen(Ticket ticket) {
		Reservation reservation = ticket.getPassengerReservation().getReservation();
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
