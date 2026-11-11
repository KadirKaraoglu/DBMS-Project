package com.dbmsproject.airline_reservation_system.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.FlightRules;
import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.dto.DtoPaymentResult;
import com.dbmsproject.airline_reservation_system.dto.DtoPaymentUI;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationSummary;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationUI;
import com.dbmsproject.airline_reservation_system.entities.EmailType;
import com.dbmsproject.airline_reservation_system.entities.ExtraService;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.FlightCabinFare;
import com.dbmsproject.airline_reservation_system.entities.LoyaltyAccount;
import com.dbmsproject.airline_reservation_system.entities.Passenger;
import com.dbmsproject.airline_reservation_system.entities.PassengerReservation;
import com.dbmsproject.airline_reservation_system.entities.PassengerReservationId;
import com.dbmsproject.airline_reservation_system.entities.Payment;
import com.dbmsproject.airline_reservation_system.entities.PaymentMethod;
import com.dbmsproject.airline_reservation_system.entities.PaymentStatus;
import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationFlight;
import com.dbmsproject.airline_reservation_system.entities.ReservationFlightId;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.entities.Seat;
import com.dbmsproject.airline_reservation_system.entities.SeatId;
import com.dbmsproject.airline_reservation_system.entities.Ticket;
import com.dbmsproject.airline_reservation_system.entities.TicketExtraService;
import com.dbmsproject.airline_reservation_system.entities.TicketExtraServiceId;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.entities.TripType;
import com.dbmsproject.airline_reservation_system.entities.UserAccount;
import com.dbmsproject.airline_reservation_system.repository.IExtraServiceRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightCabinFareRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightRepository;
import com.dbmsproject.airline_reservation_system.repository.IPassengerRepository;
import com.dbmsproject.airline_reservation_system.repository.IPaymentRepository;
import com.dbmsproject.airline_reservation_system.repository.IReservationRepository;
import com.dbmsproject.airline_reservation_system.repository.ISeatRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketRepository;
import com.dbmsproject.airline_reservation_system.repository.IUserAccountRepository;
import com.dbmsproject.airline_reservation_system.service.IEmailService;
import com.dbmsproject.airline_reservation_system.service.IReservationService;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

@Service
public class ReservationServiceImpl implements IReservationService {

	// PNR letters without 0, O, 1 and I, which are easy to mix up
	private static final String PNR_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
	// Ticket numbers: airline prefix + 10 digits = 13 digits
	private static final String TICKET_PREFIX = "204";

	private final SecureRandom random = new SecureRandom();

	private final IReservationRepository reservationRepository;
	private final IUserAccountRepository userRepository;
	private final IFlightRepository flightRepository;
	private final IFlightCabinFareRepository fareRepository;
	private final ISeatRepository seatRepository;
	private final ITicketRepository ticketRepository;
	private final IPassengerRepository passengerRepository;
	private final IExtraServiceRepository extraServiceRepository;
	private final IPaymentRepository paymentRepository;
	private final ReservationViewBuilder viewBuilder;
	private final IEmailService emailService;
	private final EntityManager entityManager;
	private final AppProperties props;
	private final Clock clock;

	@Autowired
	public ReservationServiceImpl(IReservationRepository reservationRepository, IUserAccountRepository userRepository,
			IFlightRepository flightRepository, IFlightCabinFareRepository fareRepository,
			ISeatRepository seatRepository, ITicketRepository ticketRepository,
			IPassengerRepository passengerRepository, IExtraServiceRepository extraServiceRepository,
			IPaymentRepository paymentRepository, ReservationViewBuilder viewBuilder, IEmailService emailService,
			EntityManager entityManager, AppProperties props, Clock clock) {
		this.reservationRepository = reservationRepository;
		this.userRepository = userRepository;
		this.flightRepository = flightRepository;
		this.fareRepository = fareRepository;
		this.seatRepository = seatRepository;
		this.ticketRepository = ticketRepository;
		this.passengerRepository = passengerRepository;
		this.extraServiceRepository = extraServiceRepository;
		this.paymentRepository = paymentRepository;
		this.viewBuilder = viewBuilder;
		this.emailService = emailService;
		this.entityManager = entityManager;
		this.props = props;
		this.clock = clock;
	}

	// ------------------------------------------------------------------
	// Create (F3)
	// ------------------------------------------------------------------

	/** What the service checked for one flight of the booking. */
	private record FlightPlan(Flight flight, Map<String, FlightCabinFare> faresByCabin, Map<SeatId, Seat> seatMap,
			Set<SeatId> taken) {
	}

	/** One passenger after the checks: the passenger row, one seat per flight and the extras. */
	private record PassengerPlan(Passenger passenger, boolean isNew, Map<String, Seat> seatByFlight,
			Map<String, Map<String, Integer>> extrasByFlight) {
	}

	private static String key(String flightNo, LocalDate depDate) {
		return flightNo.toUpperCase(Locale.ROOT) + "/" + depDate;
	}

	private static String key(Flight f) {
		return key(f.getId().getFlightNo(), f.getId().getDepDate());
	}

	@Override
	@Transactional
	public DtoReservation create(Long userId, DtoReservationUI request) {
		UserAccount user = loadUser(userId);
		LocalDateTime now = TimeConfig.now(clock);
		// Seats of holds that ran out a moment ago become free before the seat check
		expireHolds();

		// --- Trip and passenger count ---
		int maxPassengers = props.booking().maxPassengers();
		if (request.passengers().size() > maxPassengers) {
			throw ApiException.conflict("TOO_MANY_PASSENGERS",
					"A booking can have at most " + maxPassengers + " passengers.");
		}
		int expectedFlights = switch (request.tripType()) {
			case ONE_WAY -> 1;
			case ROUND_TRIP -> 2;
			case MULTI_CITY -> throw ApiException.badRequest("Only one-way and round trips can be booked.");
		};
		if (request.flights().size() != expectedFlights) {
			throw ApiException.badRequest(request.tripType() == TripType.ONE_WAY ? "Choose one flight."
					: "Choose an outbound and a return flight.");
		}

		// --- Flights: exist, on sale, round trip goes back, return not too early ---
		Map<String, FlightPlan> plans = new LinkedHashMap<>();
		for (DtoReservationUI.FlightRef ref : request.flights()) {
			Optional<Flight> optional = flightRepository.findDetailed(ref.flightNo().toUpperCase(Locale.ROOT),
					ref.depDate());
			if (optional.isEmpty()) {
				throw ApiException.notFound("Flight " + Formats.flightNo(ref.flightNo()) + " on "
						+ Formats.date(ref.depDate()) + " does not exist.");
			}
			Flight flight = optional.get();
			if (plans.containsKey(key(flight))) {
				throw ApiException.badRequest("The same flight was chosen twice.");
			}
			if (!FlightRules.isBookable(flight, now, props.booking())) {
				throw ApiException.conflict("FLIGHT_NOT_BOOKABLE", Formats.flightNo(flight.getId().getFlightNo())
						+ " on " + Formats.date(flight.getId().getDepDate()) + " can no longer be booked.");
			}
			plans.put(key(flight), planFlight(flight));
		}
		List<FlightPlan> flightList = new ArrayList<>(plans.values());
		if (request.tripType() == TripType.ROUND_TRIP) {
			Flight out = flightList.get(0).flight();
			Flight back = flightList.get(1).flight();
			String outFrom = out.getRoute().getDepartureAirport().getAirportCode();
			String outTo = out.getRoute().getArrivalAirport().getAirportCode();
			if (!back.getRoute().getDepartureAirport().getAirportCode().equals(outTo)
					|| !back.getRoute().getArrivalAirport().getAirportCode().equals(outFrom)) {
				throw ApiException.badRequest("The return flight must go from " + outTo + " back to " + outFrom + ".");
			}
			LocalDateTime earliestReturn = out.getArrivalTime().plusHours(props.booking().returnMinGapHours());
			if (back.getDepartureTime().isBefore(earliestReturn)) {
				throw ApiException.conflict("RETURN_TOO_EARLY", "The return flight must leave at least "
						+ props.booking().returnMinGapHours() + " hour after the outbound flight lands ("
						+ Formats.dateTime(earliestReturn) + " or later).");
			}
		}

		// --- Passengers ---
		Map<Long, Passenger> known = knownPassengers(user);
		Map<String, ExtraService> services = new HashMap<>();
		for (ExtraService s : extraServiceRepository.findAll()) {
			services.put(s.getServiceCode(), s);
		}
		Set<Long> usedPassengerIds = new HashSet<>();
		List<PassengerPlan> passengerPlans = new ArrayList<>();
		for (DtoReservationUI.PassengerUI p : request.passengers()) {
			PassengerPlan plan = planPassenger(p, known, plans, services);
			Long id = plan.passenger().getPassengerId();
			if (id != null && !usedPassengerIds.add(id)) {
				throw ApiException.conflict("DUPLICATE_PASSENGER", fullName(plan.passenger())
						+ " was added twice. Each person can be on a flight only once.");
			}
			passengerPlans.add(plan);
		}

		// --- Save. Order matters: the ticket's foreign keys point to rows saved before it. ---
		Reservation reservation = new Reservation();
		reservation.setPnr(newPnr());
		reservation.setCreatedAt(now);
		reservation.setStatus(ReservationStatus.PENDING);
		reservation.setTripType(request.tripType());
		reservation.setUser(user);
		entityManager.persist(reservation);

		for (FlightPlan fp : flightList) {
			ReservationFlight rf = new ReservationFlight();
			rf.setId(new ReservationFlightId(reservation.getPnr(), fp.flight().getId()));
			rf.setReservation(reservation);
			rf.setFlight(fp.flight());
			entityManager.persist(rf);
		}

		// The discount comes from the tier at the moment of booking
		int discount = user instanceof LoyaltyAccount member ? props.loyalty().discountFor(member.getTier()) : 0;
		Set<String> newTicketNos = new HashSet<>();
		for (PassengerPlan pp : passengerPlans) {
			Passenger passenger = pp.passenger();
			if (pp.isNew()) {
				entityManager.persist(passenger);
			}
			PassengerReservation pr = new PassengerReservation();
			pr.setId(new PassengerReservationId(reservation.getPnr(), passenger.getPassengerId()));
			pr.setReservation(reservation);
			pr.setPassenger(passenger);
			entityManager.persist(pr);

			for (FlightPlan fp : flightList) {
				Seat seat = pp.seatByFlight().get(key(fp.flight()));
				Ticket ticket = new Ticket();
				ticket.setTicketNo(newTicketNo(newTicketNos));
				ticket.setPassengerReservation(pr);
				ticket.setFlight(fp.flight());
				ticket.setSeat(seat);
				ticket.setStatus(TicketStatus.ISSUED);
				// The fare at the moment of sale; later fare changes do not touch it
				ticket.setPricePaid(fp.faresByCabin().get(seat.getCabinClass().getCabinCode()).getFare());
				entityManager.persist(ticket);

				for (Map.Entry<String, Integer> e : pp.extrasByFlight().getOrDefault(key(fp.flight()), Map.of())
						.entrySet()) {
					ExtraService service = services.get(e.getKey());
					TicketExtraService tes = new TicketExtraService();
					tes.setId(new TicketExtraServiceId(ticket.getTicketNo(), service.getServiceCode()));
					tes.setTicket(ticket);
					tes.setExtraService(service);
					tes.setQuantity(e.getValue());
					tes.setPricePaid(extraPrice(service.getUnitPrice(), e.getValue(), discount));
					entityManager.persist(tes);
				}
			}
		}

		// Two people can pick the same seat at the same moment; uk_ticket_seat lets only one through
		try {
			entityManager.flush();
		} catch (PersistenceException ex) {
			if (String.valueOf(ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage())
					.contains("uk_ticket_seat")) {
				throw ApiException.conflict("SEAT_TAKEN",
						"One of the chosen seats was just taken by someone else. Please pick another one.");
			}
			throw ex;
		}
		return viewBuilder.buildDetail(reservation);
	}

	private FlightPlan planFlight(Flight flight) {
		Map<String, FlightCabinFare> fares = new HashMap<>();
		for (FlightCabinFare fare : fareRepository.findForFlights(flight.getId().getDepDate(),
				List.of(flight.getId().getFlightNo()))) {
			fares.put(fare.getCabinClass().getCabinCode(), fare);
		}
		// The schema does not check that a seat belongs to the flight's aircraft type: this map does
		Map<SeatId, Seat> seatMap = new HashMap<>();
		for (Seat seat : seatRepository.findSeatMap(flight.getAircraft().getAircraftType().getTypeCode())) {
			seatMap.put(seat.getId(), seat);
		}
		Set<SeatId> taken = new HashSet<>();
		for (Ticket t : ticketRepository.findSeated(flight.getId().getFlightNo(), flight.getId().getDepDate(),
				TicketStatus.CANCELLED)) {
			taken.add(t.getSeat().getId());
		}
		return new FlightPlan(flight, fares, seatMap, taken);
	}

	/** The holder and everyone from the user's earlier bookings: the only passengerIds a user may send. */
	private Map<Long, Passenger> knownPassengers(UserAccount user) {
		Map<Long, Passenger> known = new HashMap<>();
		if (user.getPassenger() != null) {
			known.put(user.getPassenger().getPassengerId(), user.getPassenger());
		}
		for (Passenger p : passengerRepository.findBookedBy(user.getUserId())) {
			known.put(p.getPassengerId(), p);
		}
		return known;
	}

	private PassengerPlan planPassenger(DtoReservationUI.PassengerUI p, Map<Long, Passenger> known,
			Map<String, FlightPlan> plans, Map<String, ExtraService> services) {
		// Who: an existing passenger of this user, or a new one
		Passenger passenger;
		boolean isNew = false;
		if (p.passengerId() != null) {
			passenger = known.get(p.passengerId());
			if (passenger == null) {
				throw ApiException.notFound("Passenger " + p.passengerId() + " was not found.");
			}
		} else {
			if (isBlank(p.firstName()) || isBlank(p.lastName()) || p.dateOfBirth() == null) {
				throw ApiException.badRequest("Enter first name, last name and date of birth for every new passenger.");
			}
			passenger = findSamePerson(known, p);
			if (passenger == null) {
				passenger = new Passenger();
				passenger.setFirstName(p.firstName().trim());
				passenger.setLastName(p.lastName().trim());
				passenger.setDateOfBirth(p.dateOfBirth());
				passenger.setEmail(AccountServiceImpl.blankToNull(p.email()));
				passenger.setPhone(AccountServiceImpl.blankToNull(p.phone()));
				isNew = true;
			}
		}

		// Seats: exactly one on every flight
		if (p.seats().size() != plans.size()) {
			throw ApiException.badRequest("Pick one seat on every flight for " + fullName(passenger) + ".");
		}
		Map<String, Seat> seatByFlight = new HashMap<>();
		for (DtoReservationUI.SeatUI s : p.seats()) {
			FlightPlan fp = plans.get(key(s.flightNo(), s.depDate()));
			if (fp == null || seatByFlight.containsKey(key(fp.flight()))) {
				throw ApiException.badRequest("Pick one seat on every flight for " + fullName(passenger) + ".");
			}
			String flightName = Formats.flightNo(fp.flight().getId().getFlightNo());
			String seatName = s.row() + s.letter().toUpperCase(Locale.ROOT);
			SeatId seatId = new SeatId(fp.flight().getAircraft().getAircraftType().getTypeCode(), s.row(),
					s.letter().toUpperCase(Locale.ROOT));
			Seat seat = fp.seatMap().get(seatId);
			if (seat == null) {
				throw ApiException.conflict("SEAT_NOT_ON_AIRCRAFT",
						"Seat " + seatName + " does not exist on " + flightName + ".");
			}
			// taken also collects the seats picked by earlier passengers of this request
			if (!fp.taken().add(seatId)) {
				throw ApiException.conflict("SEAT_TAKEN",
						"Seat " + seatName + " on " + flightName + " was just taken. Please pick another one.");
			}
			if (!fp.faresByCabin().containsKey(seat.getCabinClass().getCabinCode())) {
				throw ApiException.conflict("FLIGHT_NOT_BOOKABLE",
						seat.getCabinClass().getName() + " is not sold on " + flightName + ".");
			}
			if (!isNew && ticketRepository.passengerHasTicket(fp.flight().getId().getFlightNo(),
					fp.flight().getId().getDepDate(), passenger.getPassengerId(), TicketStatus.CANCELLED)) {
				throw ApiException.conflict("DUPLICATE_PASSENGER",
						fullName(passenger) + " already has a ticket on " + flightName + ".");
			}
			seatByFlight.put(key(fp.flight()), seat);
		}

		// Extras: per flight, the same service twice is added up
		Map<String, Map<String, Integer>> extrasByFlight = new HashMap<>();
		if (p.extras() != null) {
			for (DtoReservationUI.ExtraUI e : p.extras()) {
				FlightPlan fp = plans.get(key(e.flightNo(), e.depDate()));
				if (fp == null) {
					throw ApiException.badRequest("Extras can only be added to the flights of this booking.");
				}
				String code = e.serviceCode().toUpperCase(Locale.ROOT);
				if (!services.containsKey(code)) {
					throw ApiException.badRequest("Extra service " + e.serviceCode() + " does not exist.");
				}
				extrasByFlight.computeIfAbsent(key(fp.flight()), k -> new LinkedHashMap<>()).merge(code, e.quantity(),
						Integer::sum);
			}
		}
		return new PassengerPlan(passenger, isNew, seatByFlight, extrasByFlight);
	}

	/** A "new" passenger who is already in the user's list (same name and birth date) is reused. */
	private static Passenger findSamePerson(Map<Long, Passenger> known, DtoReservationUI.PassengerUI p) {
		for (Passenger k : known.values()) {
			if (k.getFirstName().equalsIgnoreCase(p.firstName().trim())
					&& k.getLastName().equalsIgnoreCase(p.lastName().trim())
					&& k.getDateOfBirth().equals(p.dateOfBirth())) {
				return k;
			}
		}
		return null;
	}

	/** unit price x quantity, minus the tier discount, rounded to cents. */
	static BigDecimal extraPrice(BigDecimal unitPrice, int quantity, int discountPercent) {
		BigDecimal full = unitPrice.multiply(BigDecimal.valueOf(quantity));
		BigDecimal factor = BigDecimal.valueOf(100 - discountPercent).divide(BigDecimal.valueOf(100));
		return full.multiply(factor).setScale(2, RoundingMode.HALF_UP);
	}

	private String newPnr() {
		while (true) {
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < 6; i++) {
				sb.append(PNR_CHARS.charAt(random.nextInt(PNR_CHARS.length())));
			}
			if (!reservationRepository.existsById(sb.toString())) {
				return sb.toString();
			}
		}
	}

	private String newTicketNo(Set<String> usedInThisBooking) {
		while (true) {
			StringBuilder sb = new StringBuilder(TICKET_PREFIX);
			for (int i = 0; i < 10; i++) {
				sb.append(random.nextInt(10));
			}
			String no = sb.toString();
			if (!usedInThisBooking.contains(no) && !ticketRepository.existsById(no)) {
				usedInThisBooking.add(no);
				return no;
			}
		}
	}

	// ------------------------------------------------------------------
	// My Trips (F6)
	// ------------------------------------------------------------------

	@Override
	@Transactional(readOnly = true)
	public List<DtoReservationSummary> list(Long userId, String tab) {
		UserAccount user = loadUser(userId);
		LocalDateTime now = TimeConfig.now(clock);
		String which = tab == null ? "upcoming" : tab.toLowerCase(Locale.ROOT);
		Set<ReservationStatus> statuses = switch (which) {
			case "upcoming" -> EnumSet.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED);
			case "past" -> EnumSet.of(ReservationStatus.CONFIRMED);
			case "cancelled" -> EnumSet.of(ReservationStatus.CANCELLED);
			default -> throw ApiException.badRequest("tab must be upcoming, past or cancelled.");
		};
		List<Reservation> reservations = reservationRepository.findByUser_UserIdAndStatusIn(userId, statuses);
		Map<String, List<Flight>> flights = viewBuilder
				.flightsByPnr(reservations.stream().map(Reservation::getPnr).toList());

		// Upcoming: the last flight has not left yet. Past: every flight has left.
		List<Reservation> selected = new ArrayList<>();
		for (Reservation r : reservations) {
			List<Flight> fl = flights.getOrDefault(r.getPnr(), List.of());
			if (fl.isEmpty()) {
				continue;
			}
			boolean lastLeft = !fl.get(fl.size() - 1).getDepartureTime().isAfter(now);
			if (which.equals("upcoming") && lastLeft || which.equals("past") && !lastLeft) {
				continue;
			}
			selected.add(r);
		}
		Comparator<Reservation> byFirstDeparture = Comparator
				.comparing(r -> flights.get(r.getPnr()).get(0).getDepartureTime());
		switch (which) {
			case "upcoming" -> selected.sort(byFirstDeparture);
			case "past" -> selected.sort(byFirstDeparture.reversed());
			default -> selected.sort(Comparator.comparing(Reservation::getCreatedAt).reversed());
		}
		return viewBuilder.buildSummaries(user, selected, flights);
	}

	@Override
	@Transactional(readOnly = true)
	public DtoReservation get(Long userId, String pnr) {
		return viewBuilder.buildDetail(loadOwn(userId, pnr, false));
	}

	// ------------------------------------------------------------------
	// Payment (F4)
	// ------------------------------------------------------------------

	@Override
	@Transactional
	public DtoPaymentResult pay(Long userId, String pnr, DtoPaymentUI request) {
		// Locked: a double click on Pay cannot record two successful payments
		Reservation r = loadOwn(userId, pnr, true);
		LocalDateTime now = TimeConfig.now(clock);
		if (r.getStatus() == ReservationStatus.CANCELLED) {
			throw ApiException.conflict("HOLD_EXPIRED",
					"This booking was cancelled and its seats were released. Please book again.");
		}
		if (r.getStatus() != ReservationStatus.PENDING) {
			throw ApiException.conflict("NOT_PENDING", "This booking is already paid.");
		}
		if (!now.isBefore(viewBuilder.holdExpiresAt(r))) {
			// The hold job cancels it within a minute; the answer is the same already now
			throw ApiException.conflict("HOLD_EXPIRED",
					"The " + props.booking().holdMinutes() + " minutes to pay have run out and the seats were released. Please book again.");
		}

		boolean success = request.outcome() == DtoPaymentUI.Outcome.SUCCESS;
		Payment payment = new Payment();
		payment.setAmount(viewBuilder.amountDue(r.getPnr()));
		payment.setMethod(PaymentMethod.CARD);
		payment.setStatus(success ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED);
		payment.setPaidAt(now);
		payment.setReservation(r);
		paymentRepository.save(payment);

		if (success) {
			r.setStatus(ReservationStatus.CONFIRMED);
			emailService.queue(r, EmailType.BOOKING_CONFIRMED);
		}
		return new DtoPaymentResult(payment.getPaymentId(), payment.getAmount(), payment.getMethod(),
				payment.getStatus(), payment.getPaidAt(), r.getStatus());
	}

	// ------------------------------------------------------------------
	// Cancellation (F6)
	// ------------------------------------------------------------------

	@Override
	@Transactional
	public DtoReservation cancel(Long userId, String pnr) {
		Reservation r = loadOwn(userId, pnr, true);
		if (r.getStatus() == ReservationStatus.CANCELLED) {
			throw ApiException.conflict("ALREADY_CANCELLED", "This booking is already cancelled.");
		}
		if (r.getStatus() == ReservationStatus.PENDING) {
			// "Release seats": nothing was paid, so nothing to refund and no email
			cancelReservation(r, false);
			return viewBuilder.buildDetail(r);
		}
		List<Flight> flights = viewBuilder.flightsOf(r.getPnr());
		LocalDateTime cutoff = flights.get(0).getDepartureTime().minusHours(props.booking().cancelCutoffHours());
		if (!TimeConfig.now(clock).isBefore(cutoff)) {
			throw ApiException.conflict("CANCELLATION_CLOSED", "Bookings can be cancelled until "
					+ props.booking().cancelCutoffHours() + " hours before the first flight (" + Formats.dateTime(cutoff)
					+ ").");
		}
		cancelReservation(r, true);
		emailService.queue(r, EmailType.BOOKING_CANCELLED);
		return viewBuilder.buildDetail(r);
	}

	@Override
	@Transactional
	public void cancelReservation(Reservation reservation, boolean refund) {
		reservation.setStatus(ReservationStatus.CANCELLED);
		for (Ticket t : ticketRepository.findForReservations(List.of(reservation.getPnr()))) {
			t.setStatus(TicketStatus.CANCELLED);
			// uk_ticket_seat also counts cancelled tickets: without this the seat could never be sold again
			t.setSeat(null);
		}
		if (refund) {
			for (Payment p : paymentRepository.findForReservations(List.of(reservation.getPnr()))) {
				if (p.getStatus() == PaymentStatus.SUCCEEDED) {
					p.setStatus(PaymentStatus.REFUNDED);
				}
			}
		}
	}

	@Override
	@Transactional
	public void expireHolds() {
		LocalDateTime createdBefore = TimeConfig.now(clock).minusMinutes(props.booking().holdMinutes());
		for (Reservation r : reservationRepository.findExpired(ReservationStatus.PENDING, createdBefore)) {
			cancelReservation(r, false);
		}
	}

	// ------------------------------------------------------------------

	private UserAccount loadUser(Long userId) {
		Optional<UserAccount> optional = userRepository.findById(userId);
		if (optional.isEmpty()) {
			throw ApiException.unauthorized("Please sign in again.");
		}
		return optional.get();
	}

	/** Another user's booking answers 404, exactly like a booking that does not exist. */
	private Reservation loadOwn(Long userId, String pnr, boolean forUpdate) {
		String code = pnr.toUpperCase(Locale.ROOT);
		Optional<Reservation> optional = forUpdate ? reservationRepository.findForUpdate(code, userId)
				: reservationRepository.findByPnrAndUser_UserId(code, userId);
		if (optional.isEmpty()) {
			throw ApiException.notFound("Booking " + code + " was not found.");
		}
		return optional.get();
	}

	private static String fullName(Passenger p) {
		return p.getFirstName() + " " + p.getLastName();
	}

	private static boolean isBlank(String s) {
		return s == null || s.isBlank();
	}
}
