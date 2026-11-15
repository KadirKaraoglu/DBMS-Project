package com.dbmsproject.airline_reservation_system.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.FlightRules;
import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.common.error.FieldException;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlightRow;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlightUI;
import com.dbmsproject.airline_reservation_system.dto.DtoFlightStatusUI;
import com.dbmsproject.airline_reservation_system.entities.Aircraft;
import com.dbmsproject.airline_reservation_system.entities.AircraftType;
import com.dbmsproject.airline_reservation_system.entities.CabinClass;
import com.dbmsproject.airline_reservation_system.entities.DutyRole;
import com.dbmsproject.airline_reservation_system.entities.EmailType;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.FlightCabinFare;
import com.dbmsproject.airline_reservation_system.entities.FlightCabinFareId;
import com.dbmsproject.airline_reservation_system.entities.FlightCrewAssignment;
import com.dbmsproject.airline_reservation_system.entities.FlightId;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;
import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.entities.Route;
import com.dbmsproject.airline_reservation_system.entities.Ticket;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.repository.IAircraftRepository;
import com.dbmsproject.airline_reservation_system.repository.IBaggageRepository;
import com.dbmsproject.airline_reservation_system.repository.ICabinClassRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightCabinFareRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightCrewAssignmentRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightRepository;
import com.dbmsproject.airline_reservation_system.repository.IReservationFlightRepository;
import com.dbmsproject.airline_reservation_system.repository.IRouteRepository;
import com.dbmsproject.airline_reservation_system.repository.ISeatRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketRepository;
import com.dbmsproject.airline_reservation_system.service.IAdminFlightService;
import com.dbmsproject.airline_reservation_system.service.IEmailService;
import com.dbmsproject.airline_reservation_system.service.ILoyaltyService;
import com.dbmsproject.airline_reservation_system.service.IReservationService;

import jakarta.persistence.EntityManager;

@Service
public class AdminFlightServiceImpl implements IAdminFlightService {

	/** Which status may follow which. Everything else is 409 INVALID_STATUS_CHANGE. */
	private static final Map<FlightStatus, Set<FlightStatus>> ALLOWED_FROM = new EnumMap<>(FlightStatus.class);
	static {
		ALLOWED_FROM.put(FlightStatus.DELAYED, EnumSet.of(FlightStatus.SCHEDULED, FlightStatus.DELAYED));
		ALLOWED_FROM.put(FlightStatus.BOARDING, EnumSet.of(FlightStatus.SCHEDULED, FlightStatus.DELAYED));
		ALLOWED_FROM.put(FlightStatus.DEPARTED, EnumSet.of(FlightStatus.BOARDING));
		ALLOWED_FROM.put(FlightStatus.ARRIVED, EnumSet.of(FlightStatus.DEPARTED));
		ALLOWED_FROM.put(FlightStatus.CANCELLED,
				EnumSet.of(FlightStatus.SCHEDULED, FlightStatus.DELAYED, FlightStatus.BOARDING));
		// SCHEDULED is only the starting status: nothing goes back to it
	}

	/** A flight can be edited until it starts boarding. */
	private static final Set<FlightStatus> EDITABLE = EnumSet.of(FlightStatus.SCHEDULED, FlightStatus.DELAYED);

	private static final Set<DutyRole> CABIN_ROLES = EnumSet.of(DutyRole.PURSER, DutyRole.FLIGHT_ATTENDANT);

	private final IFlightRepository flightRepository;
	private final IRouteRepository routeRepository;
	private final IAircraftRepository aircraftRepository;
	private final ICabinClassRepository cabinClassRepository;
	private final IFlightCabinFareRepository fareRepository;
	private final ISeatRepository seatRepository;
	private final ITicketRepository ticketRepository;
	private final IBaggageRepository baggageRepository;
	private final IFlightCrewAssignmentRepository crewRepository;
	private final IReservationFlightRepository reservationFlightRepository;
	private final IReservationService reservationService;
	private final IEmailService emailService;
	private final ObjectProvider<ILoyaltyService> loyaltyService;
	private final EntityManager entityManager;
	private final Clock clock;

	@Autowired
	public AdminFlightServiceImpl(IFlightRepository flightRepository, IRouteRepository routeRepository,
			IAircraftRepository aircraftRepository, ICabinClassRepository cabinClassRepository,
			IFlightCabinFareRepository fareRepository, ISeatRepository seatRepository,
			ITicketRepository ticketRepository, IBaggageRepository baggageRepository,
			IFlightCrewAssignmentRepository crewRepository, IReservationFlightRepository reservationFlightRepository,
			IReservationService reservationService, IEmailService emailService,
			ObjectProvider<ILoyaltyService> loyaltyService, EntityManager entityManager, Clock clock) {
		this.flightRepository = flightRepository;
		this.routeRepository = routeRepository;
		this.aircraftRepository = aircraftRepository;
		this.cabinClassRepository = cabinClassRepository;
		this.fareRepository = fareRepository;
		this.seatRepository = seatRepository;
		this.ticketRepository = ticketRepository;
		this.baggageRepository = baggageRepository;
		this.crewRepository = crewRepository;
		this.reservationFlightRepository = reservationFlightRepository;
		this.reservationService = reservationService;
		this.emailService = emailService;
		this.loyaltyService = loyaltyService;
		this.entityManager = entityManager;
		this.clock = clock;
	}

	// ------------------------------------------------------------------
	// List and detail
	// ------------------------------------------------------------------

	@Override
	@Transactional(readOnly = true)
	public List<DtoAdminFlightRow> list(LocalDate date, String flightNo, FlightStatus status) {
		boolean noFilter = date == null && isBlank(flightNo) && status == null;
		LocalDate day = noFilter ? TimeConfig.now(clock).toLocalDate() : date;
		String prefix = isBlank(flightNo) ? null : upper(flightNo) + "%";
		List<Flight> flights = flightRepository.findForAdmin(day, prefix, status);
		if (flights.isEmpty()) {
			return List.of();
		}

		// Tickets sold per flight, one query for the whole date range of the list
		LocalDate first = flights.stream().map(f -> f.getId().getDepDate()).min(Comparator.naturalOrder()).get();
		LocalDate last = flights.stream().map(f -> f.getId().getDepDate()).max(Comparator.naturalOrder()).get();
		Map<String, Long> sold = new HashMap<>();
		for (Object[] row : ticketRepository.countSoldByFlightAndCabin(first, last, TicketStatus.CANCELLED)) {
			sold.merge(row[0] + "|" + row[1], (Long) row[3], Long::sum);
		}
		Map<String, Long> seatsByType = new HashMap<>();
		for (Map.Entry<String, Map<String, Long>> e : seatsByTypeAndCabin().entrySet()) {
			seatsByType.put(e.getKey(), e.getValue().values().stream().mapToLong(Long::longValue).sum());
		}

		List<DtoAdminFlightRow> rows = new ArrayList<>();
		for (Flight f : flights) {
			long seatsSold = sold.getOrDefault(f.getId().getFlightNo() + "|" + f.getId().getDepDate(), 0L);
			long seatsTotal = seatsByType.getOrDefault(f.getAircraft().getAircraftType().getTypeCode(), 0L);
			int load = seatsTotal == 0 ? 0 : (int) Math.round(seatsSold * 100.0 / seatsTotal);
			rows.add(new DtoAdminFlightRow(f.getId().getFlightNo(), f.getId().getDepDate(),
					f.getRoute().getDepartureAirport().getAirportCode(), f.getRoute().getArrivalAirport().getAirportCode(),
					f.getDepartureTime(), f.getStatus(), seatsSold, seatsTotal, load));
		}
		return rows;
	}

	@Override
	@Transactional(readOnly = true)
	public DtoAdminFlight get(String flightNo, LocalDate depDate) {
		Flight flight = flightRepository.findDetailed(upper(flightNo), depDate)
				.orElseThrow(() -> notFound(flightNo, depDate));
		return detail(flight);
	}

	private DtoAdminFlight detail(Flight f) {
		String flightNo = f.getId().getFlightNo();
		LocalDate depDate = f.getId().getDepDate();
		AircraftType type = f.getAircraft().getAircraftType();

		// Cabins of the aircraft type, with this flight's fare and sales
		Map<String, BigDecimal> fares = new HashMap<>();
		for (FlightCabinFare fare : fareRepository.findForFlights(depDate, List.of(flightNo))) {
			fares.put(fare.getCabinClass().getCabinCode(), fare.getFare());
		}
		Map<String, Long> sold = new HashMap<>();
		for (Object[] row : ticketRepository.countSoldByFlightAndCabin(depDate, depDate, TicketStatus.CANCELLED)) {
			if (flightNo.equals(row[0])) {
				sold.put((String) row[2], (Long) row[3]);
			}
		}
		Map<String, String> cabinNames = new HashMap<>();
		for (CabinClass c : cabinClassRepository.findAll()) {
			cabinNames.put(c.getCabinCode(), c.getName());
		}
		List<DtoAdminFlight.Cabin> cabins = new ArrayList<>();
		for (Map.Entry<String, Long> e : seatsByTypeAndCabin().getOrDefault(type.getTypeCode(), Map.of()).entrySet()) {
			cabins.add(new DtoAdminFlight.Cabin(e.getKey(), cabinNames.get(e.getKey()), fares.get(e.getKey()),
					sold.getOrDefault(e.getKey(), 0L), e.getValue()));
		}

		List<FlightCrewAssignment> assignments = crewRepository.findForFlight(flightNo, depDate);
		List<DtoAdminFlight.Crew> crew = assignments.stream()
				.map(a -> new DtoAdminFlight.Crew(a.getCrewMember().getEmployeeId(), a.getCrewMember().getFirstName(),
						a.getCrewMember().getLastName(), a.getDutyRole()))
				.toList();

		Map<String, Long> bags = new HashMap<>();
		for (Object[] row : baggageRepository.countByTicketForFlight(flightNo, depDate)) {
			bags.put((String) row[0], (Long) row[1]);
		}
		List<DtoAdminFlight.ManifestRow> manifest = new ArrayList<>();
		for (Ticket t : ticketRepository.findManifest(flightNo, depDate, TicketStatus.CANCELLED)) {
			manifest.add(new DtoAdminFlight.ManifestRow(t.getSeat().getId().getRowNo() + t.getSeat().getId().getColLetter(),
					t.getPassengerReservation().getPassenger().getFirstName(),
					t.getPassengerReservation().getPassenger().getLastName(), t.getSeat().getCabinClass().getCabinCode(),
					t.getPassengerReservation().getId().getPnr(), t.getTicketNo(), t.getStatus(),
					bags.getOrDefault(t.getTicketNo(), 0L)));
		}

		return new DtoAdminFlight(flightNo, depDate, f.getRoute().getDepartureAirport().getAirportCode(),
				f.getRoute().getArrivalAirport().getAirportCode(), f.getRoute().getDistanceMiles(), f.getDepartureTime(),
				f.getArrivalTime(), f.getStatus(),
				new DtoAdminFlight.Aircraft(f.getAircraft().getRegNo(), type.getTypeCode(), FlightRules.modelName(type)),
				cabins, crew, boardingBlockers(assignments), manifest);
	}

	/** What still stops BOARDING: a captain, a first officer and at least one cabin crew member. */
	private static List<String> boardingBlockers(List<FlightCrewAssignment> assignments) {
		Set<DutyRole> roles = EnumSet.noneOf(DutyRole.class);
		assignments.forEach(a -> roles.add(a.getDutyRole()));
		List<String> blockers = new ArrayList<>();
		if (!roles.contains(DutyRole.CAPTAIN)) {
			blockers.add("Assign a captain.");
		}
		if (!roles.contains(DutyRole.FIRST_OFFICER)) {
			blockers.add("Assign a first officer.");
		}
		if (roles.stream().noneMatch(CABIN_ROLES::contains)) {
			blockers.add("Assign at least one cabin crew member.");
		}
		return blockers;
	}

	// ------------------------------------------------------------------
	// Create and edit
	// ------------------------------------------------------------------

	@Override
	@Transactional
	public DtoAdminFlight create(DtoAdminFlightUI request) {
		if (isBlank(request.flightNo())) {
			throw new FieldException("flightNo", "Choose the flight number.");
		}
		if (request.depDate() == null) {
			throw new FieldException("depDate", "Enter the flight date.");
		}
		String flightNo = upper(request.flightNo());
		LocalDate depDate = request.depDate();
		Route route = routeRepository.findById(flightNo)
				.orElseThrow(() -> new FieldException("flightNo", "There is no route " + flightNo + ". Add the route first."));
		if (flightRepository.existsById(new FlightId(flightNo, depDate))) {
			throw ApiException.conflict("FLIGHT_EXISTS",
					Formats.flightNo(flightNo) + " already flies on " + Formats.date(depDate) + ".");
		}
		checkTimes(depDate, request.departureTime(), request.arrivalTime());
		Aircraft aircraft = aircraft(request.regNo());
		checkAircraftFree(aircraft, request.departureTime(), request.arrivalTime(), flightNo, depDate);
		Map<String, BigDecimal> fares = fares(request.fares(), aircraft.getAircraftType());

		Flight f = new Flight();
		f.setId(new FlightId(flightNo, depDate));
		f.setRoute(route);
		f.setDepartureTime(request.departureTime());
		f.setArrivalTime(request.arrivalTime());
		f.setStatus(FlightStatus.SCHEDULED);
		f.setAircraft(aircraft);
		// Composite assigned id: persist, not save()
		entityManager.persist(f);
		for (Map.Entry<String, BigDecimal> e : fares.entrySet()) {
			addFare(f, e.getKey(), e.getValue());
		}
		return detail(f);
	}

	@Override
	@Transactional
	public DtoAdminFlight update(String flightNo, LocalDate depDate, DtoAdminFlightUI request) {
		Flight f = flightRepository.findForUpdate(upper(flightNo), depDate)
				.orElseThrow(() -> notFound(flightNo, depDate));
		if (!EDITABLE.contains(f.getStatus())) {
			throw ApiException.conflict("FLIGHT_NOT_EDITABLE", "Only scheduled or delayed flights can be edited. "
					+ name(f) + " is " + f.getStatus() + ".");
		}
		checkTimes(depDate, request.departureTime(), request.arrivalTime());
		Aircraft aircraft = aircraft(request.regNo());

		// Sold seats belong to the seat map of the current type
		String currentType = f.getAircraft().getAircraftType().getTypeCode();
		if (!aircraft.getAircraftType().getTypeCode().equals(currentType) && ticketsSold(f) > 0) {
			throw ApiException.conflict("DIFFERENT_AIRCRAFT_TYPE", "Tickets are already sold on the " + currentType
					+ " seat map, so the new aircraft must also be an " + currentType + ".");
		}
		checkAircraftFree(aircraft, request.departureTime(), request.arrivalTime(), f.getId().getFlightNo(), depDate);
		checkCrewFree(f, request.departureTime(), request.arrivalTime());
		Map<String, BigDecimal> fares = fares(request.fares(), aircraft.getAircraftType());

		f.setDepartureTime(request.departureTime());
		f.setArrivalTime(request.arrivalTime());
		f.setAircraft(aircraft);

		// Fares: change the listed cabins, add new ones, stop selling the others.
		// Tickets keep their own price_paid, so sold tickets are not affected.
		for (FlightCabinFare existing : fareRepository.findForFlights(depDate, List.of(f.getId().getFlightNo()))) {
			BigDecimal fare = fares.remove(existing.getCabinClass().getCabinCode());
			if (fare == null) {
				fareRepository.delete(existing);
			} else {
				existing.setFare(fare);
			}
		}
		for (Map.Entry<String, BigDecimal> e : fares.entrySet()) {
			addFare(f, e.getKey(), e.getValue());
		}
		return detail(f);
	}

	private void addFare(Flight f, String cabinCode, BigDecimal fare) {
		FlightCabinFare row = new FlightCabinFare();
		row.setId(new FlightCabinFareId(f.getId(), cabinCode));
		row.setFlight(f);
		row.setCabinClass(cabinClassRepository.getReferenceById(cabinCode));
		row.setFare(fare);
		entityManager.persist(row);
	}

	private void checkTimes(LocalDate depDate, LocalDateTime dep, LocalDateTime arr) {
		// dep_date is the timetable date: the departure is on that day (only a delay may move it later)
		if (!dep.toLocalDate().equals(depDate)) {
			throw new FieldException("departureTime", "The departure must be on the flight date, " + Formats.date(depDate) + ".");
		}
		if (!arr.isAfter(dep)) {
			throw new FieldException("arrivalTime", "The arrival must be after the departure.");
		}
		if (!dep.isAfter(TimeConfig.now(clock))) {
			throw new FieldException("departureTime", "The departure must be in the future.");
		}
	}

	private Aircraft aircraft(String regNo) {
		String code = upper(regNo);
		return aircraftRepository.findById(code)
				.orElseThrow(() -> new FieldException("regNo", "There is no aircraft " + code + "."));
	}

	private void checkAircraftFree(Aircraft aircraft, LocalDateTime dep, LocalDateTime arr, String flightNo,
			LocalDate depDate) {
		if (flightRepository.aircraftBusy(aircraft.getRegNo(), dep, arr, flightNo, depDate, FlightStatus.CANCELLED)) {
			throw ApiException.conflict("AIRCRAFT_BUSY",
					"Aircraft " + aircraft.getRegNo() + " is on another flight at that time.");
		}
	}

	private void checkCrewFree(Flight f, LocalDateTime dep, LocalDateTime arr) {
		if (crewRepository.crewBusy(f.getId().getFlightNo(), f.getId().getDepDate(), dep, arr, FlightStatus.CANCELLED)) {
			throw ApiException.conflict("CREW_BUSY",
					"Someone in the crew of " + name(f) + " is on another flight at the new times. Change the crew first.");
		}
	}

	/** The fares of the request by cabin; every cabin must exist on the aircraft type. */
	private Map<String, BigDecimal> fares(List<DtoAdminFlightUI.FareUI> requested, AircraftType type) {
		Set<String> cabins = seatsByTypeAndCabin().getOrDefault(type.getTypeCode(), Map.of()).keySet();
		Map<String, BigDecimal> result = new LinkedHashMap<>();
		for (DtoAdminFlightUI.FareUI fare : requested) {
			String cabin = upper(fare.cabinCode());
			if (!cabins.contains(cabin)) {
				throw new FieldException("fares", "The " + type.getTypeCode() + " has no " + cabin + " cabin.");
			}
			if (result.put(cabin, Formats.cents(fare.fare())) != null) {
				throw new FieldException("fares", "Cabin " + cabin + " is listed twice.");
			}
		}
		return result;
	}

	// ------------------------------------------------------------------
	// Status changes
	// ------------------------------------------------------------------

	@Override
	@Transactional
	public DtoAdminFlight changeStatus(String flightNo, LocalDate depDate, DtoFlightStatusUI request) {
		Flight f = flightRepository.findForUpdate(upper(flightNo), depDate)
				.orElseThrow(() -> notFound(flightNo, depDate));
		FlightStatus to = request.status();
		if (!ALLOWED_FROM.getOrDefault(to, Set.of()).contains(f.getStatus())) {
			throw ApiException.conflict("INVALID_STATUS_CHANGE",
					name(f) + " is " + f.getStatus() + "; it cannot become " + to + ".");
		}
		switch (to) {
			case DELAYED -> delay(f, request);
			case BOARDING -> board(f);
			case DEPARTED -> depart(f);
			case CANCELLED -> cancel(f);
			default -> f.setStatus(to);
		}
		return detail(f);
	}

	/** New, later times; dep_date never changes, even when the delay passes midnight. */
	private void delay(Flight f, DtoFlightStatusUI request) {
		LocalDateTime dep = request.departureTime();
		LocalDateTime arr = request.arrivalTime();
		if (dep == null) {
			throw new FieldException("departureTime", "Enter the new departure time.");
		}
		if (arr == null) {
			throw new FieldException("arrivalTime", "Enter the new arrival time.");
		}
		if (!dep.isAfter(f.getDepartureTime())) {
			throw new FieldException("departureTime",
					"A delay moves the departure later than " + Formats.dateTime(f.getDepartureTime()) + ".");
		}
		if (!arr.isAfter(dep)) {
			throw new FieldException("arrivalTime", "The arrival must be after the departure.");
		}
		checkAircraftFree(f.getAircraft(), dep, arr, f.getId().getFlightNo(), f.getId().getDepDate());
		checkCrewFree(f, dep, arr);

		f.setDepartureTime(dep);
		f.setArrivalTime(arr);
		f.setStatus(FlightStatus.DELAYED);
		for (Reservation r : activeReservations(f)) {
			emailService.queue(r, EmailType.FLIGHT_DELAYED);
		}
	}

	private void board(Flight f) {
		List<String> blockers = boardingBlockers(crewRepository.findForFlight(f.getId().getFlightNo(), f.getId().getDepDate()));
		if (!blockers.isEmpty()) {
			throw ApiException.conflict("CREW_INCOMPLETE",
					name(f) + " cannot start boarding yet. " + String.join(" ", blockers));
		}
		f.setStatus(FlightStatus.BOARDING);
	}

	/** Checked-in passengers have flown; members get their miles (F11) in the same transaction. */
	private void depart(Flight f) {
		List<Ticket> boarded = ticketRepository.findByFlightAndStatus(f.getId().getFlightNo(), f.getId().getDepDate(),
				TicketStatus.CHECKED_IN);
		for (Ticket t : boarded) {
			t.setStatus(TicketStatus.BOARDED);
		}
		f.setStatus(FlightStatus.DEPARTED);
		if (!boarded.isEmpty()) {
			// Until F11 adds LoyaltyServiceImpl there is no bean, and no miles are given
			loyaltyService.ifAvailable(loyalty -> loyalty.creditMiles(boarded));
		}
	}

	/** Every booking on the flight is cancelled with a full refund, and its holder is emailed. */
	private void cancel(Flight f) {
		for (Reservation r : activeReservations(f)) {
			reservationService.cancelReservation(r, true);
			emailService.queue(r, EmailType.FLIGHT_CANCELLED);
		}
		f.setStatus(FlightStatus.CANCELLED);
	}

	private List<Reservation> activeReservations(Flight f) {
		return reservationFlightRepository.findActiveReservations(f.getId().getFlightNo(), f.getId().getDepDate(),
				ReservationStatus.CANCELLED);
	}

	// ------------------------------------------------------------------

	private long ticketsSold(Flight f) {
		long total = 0;
		for (Object[] row : ticketRepository.countSoldByFlightAndCabin(f.getId().getDepDate(), f.getId().getDepDate(),
				TicketStatus.CANCELLED)) {
			if (f.getId().getFlightNo().equals(row[0])) {
				total += (Long) row[3];
			}
		}
		return total;
	}

	/** typeCode -> cabinCode -> seats, cabins in code order (BUS before ECO) */
	private Map<String, Map<String, Long>> seatsByTypeAndCabin() {
		Map<String, Map<String, Long>> result = new HashMap<>();
		for (Object[] row : seatRepository.countByTypeAndCabin()) {
			result.computeIfAbsent((String) row[0], k -> new TreeMap<>()).put((String) row[1], (Long) row[2]);
		}
		return result;
	}

	private static ApiException notFound(String flightNo, LocalDate depDate) {
		return ApiException.notFound("Flight " + Formats.flightNo(upper(flightNo)) + " on " + Formats.date(depDate)
				+ " was not found.");
	}

	private static String name(Flight f) {
		return Formats.flightNo(f.getId().getFlightNo()) + " on " + Formats.date(f.getId().getDepDate());
	}

	private static String upper(String s) {
		return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
	}

	private static boolean isBlank(String s) {
		return s == null || s.isBlank();
	}
}
