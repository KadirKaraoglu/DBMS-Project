package com.dbmsproject.airline_reservation_system.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.dto.DtoPayment;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationSummary;
import com.dbmsproject.airline_reservation_system.entities.Baggage;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;
import com.dbmsproject.airline_reservation_system.entities.LoyaltyAccount;
import com.dbmsproject.airline_reservation_system.entities.PassengerReservation;
import com.dbmsproject.airline_reservation_system.entities.Payment;
import com.dbmsproject.airline_reservation_system.entities.PaymentStatus;
import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationFlight;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.entities.Ticket;
import com.dbmsproject.airline_reservation_system.entities.TicketExtraService;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.entities.UserAccount;
import com.dbmsproject.airline_reservation_system.repository.IBaggageRepository;
import com.dbmsproject.airline_reservation_system.repository.IPassengerReservationRepository;
import com.dbmsproject.airline_reservation_system.repository.IPaymentRepository;
import com.dbmsproject.airline_reservation_system.repository.IReservationFlightRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketExtraServiceRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketRepository;

/**
 * Builds the JSON of a booking (detail and My Trips rows) from the database. Used by the customer
 * endpoints, the emails and later the admin screens, so every screen shows the same numbers.
 * Must be called inside a transaction.
 */
@Component
public class ReservationViewBuilder {

	/** The "Extra checked bag" service: each one bought adds one bag to the allowance. */
	public static final String EXTRA_BAG_CODE = "XBAG";

	// Check-in is possible while the flight has not left yet
	private static final Set<FlightStatus> CHECK_IN_STATUSES = EnumSet.of(FlightStatus.SCHEDULED,
			FlightStatus.DELAYED, FlightStatus.BOARDING);

	private final IReservationFlightRepository reservationFlightRepository;
	private final IPassengerReservationRepository passengerReservationRepository;
	private final ITicketRepository ticketRepository;
	private final ITicketExtraServiceRepository extraRepository;
	private final IBaggageRepository baggageRepository;
	private final IPaymentRepository paymentRepository;
	private final AppProperties props;
	private final Clock clock;

	@Autowired
	public ReservationViewBuilder(IReservationFlightRepository reservationFlightRepository,
			IPassengerReservationRepository passengerReservationRepository, ITicketRepository ticketRepository,
			ITicketExtraServiceRepository extraRepository, IBaggageRepository baggageRepository,
			IPaymentRepository paymentRepository, AppProperties props, Clock clock) {
		this.reservationFlightRepository = reservationFlightRepository;
		this.passengerReservationRepository = passengerReservationRepository;
		this.ticketRepository = ticketRepository;
		this.extraRepository = extraRepository;
		this.baggageRepository = baggageRepository;
		this.paymentRepository = paymentRepository;
		this.props = props;
		this.clock = clock;
	}

	public LocalDateTime holdExpiresAt(Reservation r) {
		return r.getCreatedAt().plusMinutes(props.booking().holdMinutes());
	}

	public LocalDateTime checkInOpensAt(Flight f) {
		return f.getDepartureTime().minusHours(props.booking().checkInOpensHours());
	}

	public LocalDateTime checkInClosesAt(Flight f) {
		return f.getDepartureTime().minusHours(props.booking().checkInClosesHours());
	}

	public boolean isCheckInOpen(Reservation r, Flight f, LocalDateTime now) {
		return r.getStatus() == ReservationStatus.CONFIRMED && CHECK_IN_STATUSES.contains(f.getStatus())
				&& !now.isBefore(checkInOpensAt(f)) && now.isBefore(checkInClosesAt(f));
	}

	/** Flights of one booking in travel order. */
	public List<Flight> flightsOf(String pnr) {
		return reservationFlightRepository.findForReservations(List.of(pnr)).stream().map(ReservationFlight::getFlight)
				.toList();
	}

	/** Sum of the tickets' and extras' price_paid: the amount to pay (no tax line). */
	public BigDecimal amountDue(String pnr) {
		BigDecimal tickets = ticketRepository.findForReservations(List.of(pnr)).stream().map(Ticket::getPricePaid)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal extras = extraRepository.findForReservation(pnr).stream().map(TicketExtraService::getPricePaid)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		return Formats.cents(tickets.add(extras));
	}

	public DtoReservation buildDetail(Reservation r) {
		LocalDateTime now = TimeConfig.now(clock);
		String pnr = r.getPnr();

		List<Flight> flights = flightsOf(pnr);
		List<DtoReservation.Flight> flightRows = new ArrayList<>();
		for (Flight f : flights) {
			flightRows.add(new DtoReservation.Flight(f.getId().getFlightNo(), f.getId().getDepDate(),
					f.getRoute().getDepartureAirport().getAirportCode(),
					f.getRoute().getArrivalAirport().getAirportCode(), f.getDepartureTime(), f.getArrivalTime(),
					f.getStatus(), checkInOpensAt(f), checkInClosesAt(f), isCheckInOpen(r, f, now)));
		}

		// Extras and bags grouped by ticket number
		Map<String, List<DtoReservation.Extra>> extrasByTicket = new HashMap<>();
		Map<String, Integer> extraBagsByTicket = new HashMap<>();
		BigDecimal extrasTotal = BigDecimal.ZERO;
		BigDecimal extrasFullPrice = BigDecimal.ZERO;
		for (TicketExtraService e : extraRepository.findForReservation(pnr)) {
			String ticketNo = e.getId().getTicketNo();
			extrasByTicket.computeIfAbsent(ticketNo, k -> new ArrayList<>()).add(new DtoReservation.Extra(
					e.getExtraService().getServiceCode(), e.getExtraService().getName(), e.getQuantity(),
					e.getPricePaid()));
			if (EXTRA_BAG_CODE.equals(e.getExtraService().getServiceCode())) {
				extraBagsByTicket.merge(ticketNo, e.getQuantity(), Integer::sum);
			}
			extrasTotal = extrasTotal.add(e.getPricePaid());
			extrasFullPrice = extrasFullPrice
					.add(e.getExtraService().getUnitPrice().multiply(BigDecimal.valueOf(e.getQuantity())));
		}
		Map<String, List<DtoReservation.Bag>> bagsByTicket = new HashMap<>();
		for (Baggage b : baggageRepository.findForReservation(pnr)) {
			bagsByTicket.computeIfAbsent(b.getTicket().getTicketNo(), k -> new ArrayList<>())
					.add(new DtoReservation.Bag(b.getTagNo(), b.getBagType(), b.getWeightKg()));
		}

		// Passengers in the order they were added, each with their tickets in travel order
		Map<Long, List<DtoReservation.Ticket>> ticketsByPassenger = new LinkedHashMap<>();
		BigDecimal ticketsTotal = BigDecimal.ZERO;
		for (Ticket t : ticketRepository.findForReservations(List.of(pnr))) {
			DtoReservation.SeatRef seat = null;
			String cabinCode = null;
			String cabinName = null;
			if (t.getSeat() != null) {
				seat = new DtoReservation.SeatRef(t.getSeat().getId().getRowNo(), t.getSeat().getId().getColLetter());
				cabinCode = t.getSeat().getCabinClass().getCabinCode();
				cabinName = t.getSeat().getCabinClass().getName();
			}
			int allowance = props.booking().freeBags() + extraBagsByTicket.getOrDefault(t.getTicketNo(), 0);
			ticketsByPassenger.computeIfAbsent(t.getPassengerReservation().getId().getPassengerId(),
					k -> new ArrayList<>())
					.add(new DtoReservation.Ticket(t.getTicketNo(), t.getFlight().getId().getFlightNo(),
							t.getFlight().getId().getDepDate(), seat, cabinCode, cabinName, t.getStatus(),
							t.getPricePaid(), t.getCheckInTime(), extrasByTicket.getOrDefault(t.getTicketNo(), List.of()),
							bagsByTicket.getOrDefault(t.getTicketNo(), List.of()), allowance));
			ticketsTotal = ticketsTotal.add(t.getPricePaid());
		}
		List<DtoReservation.Passenger> passengers = new ArrayList<>();
		for (PassengerReservation pr : passengerReservationRepository.findForReservations(List.of(pnr))) {
			passengers.add(new DtoReservation.Passenger(pr.getPassenger().getPassengerId(),
					pr.getPassenger().getFirstName(), pr.getPassenger().getLastName(),
					ticketsByPassenger.getOrDefault(pr.getPassenger().getPassengerId(), List.of())));
		}

		// The discount is not stored; it is read back from what the extras cost and their list price
		int discount = 0;
		if (extrasFullPrice.signum() > 0) {
			discount = BigDecimal.valueOf(100)
					.subtract(extrasTotal.multiply(BigDecimal.valueOf(100)).divide(extrasFullPrice, 0, RoundingMode.HALF_UP))
					.intValue();
		}
		DtoReservation.Totals totals = new DtoReservation.Totals(Formats.cents(ticketsTotal),
				Formats.cents(extrasTotal), Formats.cents(ticketsTotal.add(extrasTotal)), discount);

		List<DtoPayment> payments = paymentRepository.findForReservations(List.of(pnr)).stream().map(DtoPayment::of)
				.toList();

		LocalDateTime cancellableUntil = flights.isEmpty() ? null
				: flights.get(0).getDepartureTime().minusHours(props.booking().cancelCutoffHours());
		boolean canCancel = r.getStatus() == ReservationStatus.PENDING || (r.getStatus() == ReservationStatus.CONFIRMED
				&& cancellableUntil != null && now.isBefore(cancellableUntil));
		LocalDateTime holdExpiresAt = r.getStatus() == ReservationStatus.PENDING ? holdExpiresAt(r) : null;

		return new DtoReservation(pnr, r.getStatus(), r.getTripType(), r.getCreatedAt(), holdExpiresAt,
				cancellableUntil, canCancel, totals, flightRows, passengers, payments);
	}

	/**
	 * My Trips rows of one user's bookings. A handful of queries for the whole list, not per booking.
	 * The user is passed in (loaded with findById): a lazy reservation.getUser() proxy would never be
	 * an instanceof LoyaltyAccount.
	 */
	public List<DtoReservationSummary> buildSummaries(UserAccount user, List<Reservation> reservations,
			Map<String, List<Flight>> flightsByPnr) {
		return buildSummaries(Map.of(user.getUserId(), user), reservations, flightsByPnr);
	}

	/**
	 * Rows of bookings that may belong to several users (the admin lists). usersById holds the
	 * account of every booking, loaded as real entities (not lazy proxies), for the same reason as above.
	 */
	public List<DtoReservationSummary> buildSummaries(Map<Long, UserAccount> usersById, List<Reservation> reservations,
			Map<String, List<Flight>> flightsByPnr) {
		if (reservations.isEmpty()) {
			return List.of();
		}
		LocalDateTime now = TimeConfig.now(clock);
		List<String> pnrs = reservations.stream().map(Reservation::getPnr).toList();

		Map<String, Integer> passengerCounts = new HashMap<>();
		for (PassengerReservation pr : passengerReservationRepository.findForReservations(pnrs)) {
			passengerCounts.merge(pr.getId().getPnr(), 1, Integer::sum);
		}
		Map<String, BigDecimal> refunds = new HashMap<>();
		for (Payment p : paymentRepository.findForReservations(pnrs)) {
			if (p.getStatus() == PaymentStatus.REFUNDED) {
				refunds.merge(p.getReservation().getPnr(), p.getAmount(), BigDecimal::add);
			}
		}
		// Miles: the account holder's own boarded tickets, for loyalty members only.
		// getUserId() on a lazy user proxy does not load it.
		Map<String, Long> memberHolderByPnr = new HashMap<>();
		for (Reservation r : reservations) {
			if (usersById.get(r.getUser().getUserId()) instanceof LoyaltyAccount member && member.getPassenger() != null) {
				memberHolderByPnr.put(r.getPnr(), member.getPassenger().getPassengerId());
			}
		}
		Map<String, Integer> miles = new HashMap<>();
		if (!memberHolderByPnr.isEmpty()) {
			for (Ticket t : ticketRepository.findForReservations(memberHolderByPnr.keySet())) {
				String pnr = t.getPassengerReservation().getId().getPnr();
				if (t.getStatus() == TicketStatus.BOARDED
						&& t.getPassengerReservation().getId().getPassengerId().equals(memberHolderByPnr.get(pnr))) {
					miles.merge(pnr, t.getFlight().getRoute().getDistanceMiles(), Integer::sum);
				}
			}
		}

		List<DtoReservationSummary> rows = new ArrayList<>();
		for (Reservation r : reservations) {
			List<Flight> flights = flightsByPnr.getOrDefault(r.getPnr(), List.of());
			if (flights.isEmpty()) {
				continue;
			}
			Flight firstFlight = flights.get(0);
			Flight lastFlight = flights.get(flights.size() - 1);
			boolean checkInOpen = false;
			LocalDateTime checkInOpensAt = null;
			for (Flight f : flights) {
				checkInOpen = checkInOpen || isCheckInOpen(r, f, now);
				if (checkInOpensAt == null && f.getDepartureTime().isAfter(now)) {
					checkInOpensAt = checkInOpensAt(f);
				}
			}
			rows.add(new DtoReservationSummary(r.getPnr(), r.getStatus(), r.getTripType(),
					firstFlight.getRoute().getDepartureAirport().getAirportCode(),
					firstFlight.getRoute().getArrivalAirport().getAirportCode(), firstFlight.getDepartureTime(),
					lastFlight.getDepartureTime(), passengerCounts.getOrDefault(r.getPnr(), 0),
					r.getStatus() == ReservationStatus.PENDING ? holdExpiresAt(r) : null, checkInOpen, checkInOpensAt,
					miles.get(r.getPnr()), refunds.containsKey(r.getPnr()) ? Formats.cents(refunds.get(r.getPnr())) : null));
		}
		return rows;
	}

	/** Flights of many bookings at once, grouped by PNR in travel order. */
	public Map<String, List<Flight>> flightsByPnr(List<String> pnrs) {
		Map<String, List<Flight>> result = new HashMap<>();
		if (pnrs.isEmpty()) {
			return result;
		}
		for (ReservationFlight rf : reservationFlightRepository.findForReservations(pnrs)) {
			result.computeIfAbsent(rf.getId().getPnr(), k -> new ArrayList<>()).add(rf.getFlight());
		}
		for (List<Flight> flights : result.values()) {
			flights.sort(Comparator.comparing(Flight::getDepartureTime));
		}
		return result;
	}
}
