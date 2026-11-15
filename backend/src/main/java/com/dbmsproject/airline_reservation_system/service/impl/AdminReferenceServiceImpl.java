package com.dbmsproject.airline_reservation_system.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.common.error.FieldException;
import com.dbmsproject.airline_reservation_system.dto.DtoAircraft;
import com.dbmsproject.airline_reservation_system.dto.DtoAircraftType;
import com.dbmsproject.airline_reservation_system.dto.DtoAircraftUI;
import com.dbmsproject.airline_reservation_system.dto.DtoAirport;
import com.dbmsproject.airline_reservation_system.dto.DtoAirportUI;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraService;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraServiceUI;
import com.dbmsproject.airline_reservation_system.dto.DtoRoute;
import com.dbmsproject.airline_reservation_system.dto.DtoRouteUI;
import com.dbmsproject.airline_reservation_system.entities.Aircraft;
import com.dbmsproject.airline_reservation_system.entities.AircraftType;
import com.dbmsproject.airline_reservation_system.entities.Airport;
import com.dbmsproject.airline_reservation_system.entities.ExtraService;
import com.dbmsproject.airline_reservation_system.entities.Route;
import com.dbmsproject.airline_reservation_system.repository.IAircraftRepository;
import com.dbmsproject.airline_reservation_system.repository.IAircraftTypeRepository;
import com.dbmsproject.airline_reservation_system.repository.IAirportRepository;
import com.dbmsproject.airline_reservation_system.repository.IExtraServiceRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightRepository;
import com.dbmsproject.airline_reservation_system.repository.IRouteRepository;
import com.dbmsproject.airline_reservation_system.repository.ISeatRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketExtraServiceRepository;
import com.dbmsproject.airline_reservation_system.service.IAdminReferenceService;

import jakarta.persistence.EntityManager;

/**
 * The admin's reference data. Codes are stored in upper case. A row that other records use cannot
 * be deleted (409 IN_USE), and a change that would rewrite the meaning of existing flights is refused.
 */
@Service
public class AdminReferenceServiceImpl implements IAdminReferenceService {

	private final IAirportRepository airportRepository;
	private final IRouteRepository routeRepository;
	private final IAircraftTypeRepository aircraftTypeRepository;
	private final IAircraftRepository aircraftRepository;
	private final ISeatRepository seatRepository;
	private final IExtraServiceRepository extraServiceRepository;
	private final IFlightRepository flightRepository;
	private final ITicketExtraServiceRepository ticketExtraRepository;
	private final EntityManager entityManager;

	@Autowired
	public AdminReferenceServiceImpl(IAirportRepository airportRepository, IRouteRepository routeRepository,
			IAircraftTypeRepository aircraftTypeRepository, IAircraftRepository aircraftRepository,
			ISeatRepository seatRepository, IExtraServiceRepository extraServiceRepository,
			IFlightRepository flightRepository, ITicketExtraServiceRepository ticketExtraRepository,
			EntityManager entityManager) {
		this.airportRepository = airportRepository;
		this.routeRepository = routeRepository;
		this.aircraftTypeRepository = aircraftTypeRepository;
		this.aircraftRepository = aircraftRepository;
		this.seatRepository = seatRepository;
		this.extraServiceRepository = extraServiceRepository;
		this.flightRepository = flightRepository;
		this.ticketExtraRepository = ticketExtraRepository;
		this.entityManager = entityManager;
	}

	// ------------------------------------------------------------------
	// Airports
	// ------------------------------------------------------------------

	@Override
	@Transactional(readOnly = true)
	public List<DtoAirport> listAirports() {
		return airportRepository.findAll(Sort.by("airportCode")).stream().map(DtoAirport::of).toList();
	}

	@Override
	@Transactional
	public DtoAirport createAirport(DtoAirportUI request) {
		String code = required("code", request.code(), "Enter the 3-letter airport code.");
		if (airportRepository.existsById(code)) {
			throw ApiException.conflict("ALREADY_EXISTS", "Airport " + code + " already exists.");
		}
		Airport a = new Airport();
		a.setAirportCode(code);
		fill(a, request);
		// The code is an assigned id: persist, not save() (which would run a merge)
		entityManager.persist(a);
		return DtoAirport.of(a);
	}

	@Override
	@Transactional
	public DtoAirport updateAirport(String code, DtoAirportUI request) {
		Airport a = airportRepository.findById(upper(code))
				.orElseThrow(() -> ApiException.notFound("Airport " + upper(code) + " was not found."));
		fill(a, request);
		return DtoAirport.of(a);
	}

	@Override
	@Transactional
	public void deleteAirport(String code) {
		Airport a = airportRepository.findById(upper(code))
				.orElseThrow(() -> ApiException.notFound("Airport " + upper(code) + " was not found."));
		if (routeRepository.usesAirport(a.getAirportCode())) {
			throw inUse("Routes still use this airport.");
		}
		airportRepository.delete(a);
	}

	private static void fill(Airport a, DtoAirportUI request) {
		a.setName(request.name().trim());
		a.setCity(request.city().trim());
		a.setCountry(request.country().trim());
	}

	// ------------------------------------------------------------------
	// Routes
	// ------------------------------------------------------------------

	@Override
	@Transactional(readOnly = true)
	public List<DtoRoute> listRoutes() {
		return routeRepository.findAllWithAirports().stream().map(DtoRoute::of).toList();
	}

	@Override
	@Transactional
	public DtoRoute createRoute(DtoRouteUI request) {
		String flightNo = required("flightNo", request.flightNo(), "Enter the flight number.");
		if (routeRepository.existsById(flightNo)) {
			throw ApiException.conflict("ALREADY_EXISTS", "Flight number " + flightNo + " already has a route.");
		}
		Route r = new Route();
		r.setFlightNo(flightNo);
		fill(r, request);
		entityManager.persist(r);
		return DtoRoute.of(r);
	}

	@Override
	@Transactional
	public DtoRoute updateRoute(String flightNo, DtoRouteUI request) {
		Route r = routeRepository.findById(upper(flightNo))
				.orElseThrow(() -> ApiException.notFound("Route " + upper(flightNo) + " was not found."));
		boolean airportsChange = !r.getDepartureAirport().getAirportCode().equals(upper(request.from()))
				|| !r.getArrivalAirport().getAirportCode().equals(upper(request.to()));
		// Existing flights and their tickets were sold for these airports
		if (airportsChange && flightRepository.existsById_FlightNo(r.getFlightNo())) {
			throw inUse("Flights already use this route, so its airports cannot change. Only the distance can.");
		}
		fill(r, request);
		return DtoRoute.of(r);
	}

	@Override
	@Transactional
	public void deleteRoute(String flightNo) {
		Route r = routeRepository.findById(upper(flightNo))
				.orElseThrow(() -> ApiException.notFound("Route " + upper(flightNo) + " was not found."));
		if (flightRepository.existsById_FlightNo(r.getFlightNo())) {
			throw inUse("Flights still use this route.");
		}
		routeRepository.delete(r);
	}

	private void fill(Route r, DtoRouteUI request) {
		String from = upper(request.from());
		String to = upper(request.to());
		if (from.equals(to)) {
			throw new FieldException("to", "The arrival airport must differ from the departure airport.");
		}
		r.setDepartureAirport(airportRepository.findById(from)
				.orElseThrow(() -> new FieldException("from", "There is no airport " + from + ".")));
		r.setArrivalAirport(airportRepository.findById(to)
				.orElseThrow(() -> new FieldException("to", "There is no airport " + to + ".")));
		r.setDistanceMiles(request.distanceMiles());
	}

	// ------------------------------------------------------------------
	// Aircraft types (read-only) and aircraft
	// ------------------------------------------------------------------

	@Override
	@Transactional(readOnly = true)
	public List<DtoAircraftType> listAircraftTypes() {
		// [typeCode, cabinCode, seat count] for every type in one query
		Map<String, Map<String, Long>> seats = new HashMap<>();
		for (Object[] row : seatRepository.countByTypeAndCabin()) {
			seats.computeIfAbsent((String) row[0], k -> new TreeMap<>()).put((String) row[1], (Long) row[2]);
		}
		List<DtoAircraftType> result = new ArrayList<>();
		for (AircraftType t : aircraftTypeRepository.findAll(Sort.by("typeCode"))) {
			result.add(new DtoAircraftType(t.getTypeCode(), t.getModel(), t.getManufacturer(),
					seats.getOrDefault(t.getTypeCode(), Map.of())));
		}
		return result;
	}

	@Override
	@Transactional(readOnly = true)
	public List<DtoAircraft> listAircraft() {
		return aircraftRepository.findAllWithType().stream().map(DtoAircraft::of).toList();
	}

	@Override
	@Transactional
	public DtoAircraft createAircraft(DtoAircraftUI request) {
		String regNo = required("regNo", request.regNo(), "Enter the registration, for example N313SH.");
		if (aircraftRepository.existsById(regNo)) {
			throw ApiException.conflict("ALREADY_EXISTS", "Aircraft " + regNo + " already exists.");
		}
		Aircraft a = new Aircraft();
		a.setRegNo(regNo);
		a.setAircraftType(type(request.typeCode()));
		a.setInServiceSince(request.inServiceSince());
		entityManager.persist(a);
		return DtoAircraft.of(a);
	}

	@Override
	@Transactional
	public DtoAircraft updateAircraft(String regNo, DtoAircraftUI request) {
		Aircraft a = aircraftRepository.findById(upper(regNo))
				.orElseThrow(() -> ApiException.notFound("Aircraft " + upper(regNo) + " was not found."));
		AircraftType newType = type(request.typeCode());
		// The seat map comes from the type: flights of this aircraft have tickets on those seats
		if (!newType.getTypeCode().equals(a.getAircraftType().getTypeCode())
				&& flightRepository.existsByAircraft_RegNo(a.getRegNo())) {
			throw inUse("This aircraft already has flights, so its type cannot change.");
		}
		a.setAircraftType(newType);
		a.setInServiceSince(request.inServiceSince());
		return DtoAircraft.of(a);
	}

	@Override
	@Transactional
	public void deleteAircraft(String regNo) {
		Aircraft a = aircraftRepository.findById(upper(regNo))
				.orElseThrow(() -> ApiException.notFound("Aircraft " + upper(regNo) + " was not found."));
		if (flightRepository.existsByAircraft_RegNo(a.getRegNo())) {
			throw inUse("Flights still use this aircraft.");
		}
		aircraftRepository.delete(a);
	}

	private AircraftType type(String typeCode) {
		String code = upper(typeCode);
		return aircraftTypeRepository.findById(code)
				.orElseThrow(() -> new FieldException("typeCode", "There is no aircraft type " + code + "."));
	}

	// ------------------------------------------------------------------
	// Extra services
	// ------------------------------------------------------------------

	@Override
	@Transactional(readOnly = true)
	public List<DtoExtraService> listExtraServices() {
		return extraServiceRepository.findAll(Sort.by("serviceCode")).stream().map(DtoExtraService::of).toList();
	}

	@Override
	@Transactional
	public DtoExtraService createExtraService(DtoExtraServiceUI request) {
		String code = required("code", request.code(), "Enter the code.");
		if (extraServiceRepository.existsById(code)) {
			throw ApiException.conflict("ALREADY_EXISTS", "Extra service " + code + " already exists.");
		}
		ExtraService e = new ExtraService();
		e.setServiceCode(code);
		e.setName(request.name().trim());
		e.setUnitPrice(Formats.cents(request.unitPrice()));
		entityManager.persist(e);
		return DtoExtraService.of(e);
	}

	@Override
	@Transactional
	public DtoExtraService updateExtraService(String code, DtoExtraServiceUI request) {
		ExtraService e = extraServiceRepository.findById(upper(code))
				.orElseThrow(() -> ApiException.notFound("Extra service " + upper(code) + " was not found."));
		e.setName(request.name().trim());
		// Tickets keep their own price_paid, so a new price only affects new bookings
		e.setUnitPrice(Formats.cents(request.unitPrice()));
		return DtoExtraService.of(e);
	}

	@Override
	@Transactional
	public void deleteExtraService(String code) {
		ExtraService e = extraServiceRepository.findById(upper(code))
				.orElseThrow(() -> ApiException.notFound("Extra service " + upper(code) + " was not found."));
		if (ticketExtraRepository.existsByExtraService_ServiceCode(e.getServiceCode())) {
			throw inUse("Tickets already include this extra service.");
		}
		extraServiceRepository.delete(e);
	}

	// ------------------------------------------------------------------

	private static String upper(String s) {
		return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
	}

	/** The code of a new row: required on POST (on PUT it comes from the path). */
	private static String required(String field, String value, String message) {
		if (value == null || value.isBlank()) {
			throw new FieldException(field, message);
		}
		return upper(value);
	}

	private static ApiException inUse(String message) {
		return ApiException.conflict("IN_USE", message);
	}
}
