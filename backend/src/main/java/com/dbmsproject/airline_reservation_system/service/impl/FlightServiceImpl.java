package com.dbmsproject.airline_reservation_system.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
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
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.dto.DtoFlightOption;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatMap;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.FlightCabinFare;
import com.dbmsproject.airline_reservation_system.entities.Seat;
import com.dbmsproject.airline_reservation_system.entities.SeatId;
import com.dbmsproject.airline_reservation_system.entities.Ticket;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.repository.IFlightCabinFareRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightRepository;
import com.dbmsproject.airline_reservation_system.repository.ISeatRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketRepository;
import com.dbmsproject.airline_reservation_system.service.IFlightService;

@Service
@Transactional(readOnly = true)
public class FlightServiceImpl implements IFlightService {

	private final IFlightRepository flightRepository;
	private final IFlightCabinFareRepository fareRepository;
	private final ISeatRepository seatRepository;
	private final ITicketRepository ticketRepository;
	private final AppProperties props;
	private final Clock clock;

	@Autowired
	public FlightServiceImpl(IFlightRepository flightRepository, IFlightCabinFareRepository fareRepository,
			ISeatRepository seatRepository, ITicketRepository ticketRepository, AppProperties props, Clock clock) {
		this.flightRepository = flightRepository;
		this.fareRepository = fareRepository;
		this.seatRepository = seatRepository;
		this.ticketRepository = ticketRepository;
		this.props = props;
		this.clock = clock;
	}

	@Override
	public List<DtoFlightOption> search(String from, String to, LocalDate date, int passengers,
			LocalDateTime departAfter) {
		LocalDateTime now = TimeConfig.now(clock);
		if (date.isBefore(now.toLocalDate())) {
			throw ApiException.badRequest("Pick today or a later date.");
		}
		if (passengers < 1 || passengers > props.booking().maxPassengers()) {
			throw ApiException.badRequest("Choose 1 to " + props.booking().maxPassengers() + " passengers.");
		}
		String fromCode = from.trim().toUpperCase(Locale.ROOT);
		String toCode = to.trim().toUpperCase(Locale.ROOT);
		if (fromCode.equals(toCode)) {
			throw ApiException.badRequest("Departure and arrival airports must be different.");
		}

		// Sales close 1 hour before departure; for a return, also not before departAfter
		LocalDateTime earliest = now.plusHours(props.booking().salesCloseHours());
		if (departAfter != null && departAfter.isAfter(earliest)) {
			earliest = departAfter;
		}
		List<Flight> flights = flightRepository.search(fromCode, toCode, date, FlightRules.ON_SALE, earliest);
		if (flights.isEmpty()) {
			return List.of();
		}

		// Three small queries for the whole list instead of several per flight
		List<String> flightNos = flights.stream().map(f -> f.getId().getFlightNo()).toList();
		Map<String, List<FlightCabinFare>> faresByFlight = new HashMap<>();
		for (FlightCabinFare fare : fareRepository.findForFlights(date, flightNos)) {
			faresByFlight.computeIfAbsent(fare.getId().getFlightId().getFlightNo(), k -> new ArrayList<>()).add(fare);
		}
		Map<String, Long> seatsByTypeAndCabin = new HashMap<>();
		for (Object[] row : seatRepository.countByTypeAndCabin()) {
			seatsByTypeAndCabin.put(row[0] + "/" + row[1], (Long) row[2]);
		}
		Map<String, Long> soldByFlightAndCabin = new HashMap<>();
		for (Object[] row : ticketRepository.countSold(date, flightNos, TicketStatus.CANCELLED)) {
			soldByFlightAndCabin.put(row[0] + "/" + row[1], (Long) row[2]);
		}

		List<DtoFlightOption> result = new ArrayList<>();
		for (Flight flight : flights) {
			String flightNo = flight.getId().getFlightNo();
			String typeCode = flight.getAircraft().getAircraftType().getTypeCode();
			List<DtoFlightOption.Cabin> cabins = new ArrayList<>();
			for (FlightCabinFare fare : faresByFlight.getOrDefault(flightNo, List.of())) {
				String cabinCode = fare.getCabinClass().getCabinCode();
				long total = seatsByTypeAndCabin.getOrDefault(typeCode + "/" + cabinCode, 0L);
				long sold = soldByFlightAndCabin.getOrDefault(flightNo + "/" + cabinCode, 0L);
				long left = Math.max(0, total - sold);
				cabins.add(new DtoFlightOption.Cabin(cabinCode, fare.getCabinClass().getName(), fare.getFare(), left,
						left < passengers));
			}
			result.add(new DtoFlightOption(flightNo, flight.getId().getDepDate(),
					flight.getRoute().getDepartureAirport().getAirportCode(),
					flight.getRoute().getArrivalAirport().getAirportCode(), flight.getDepartureTime(),
					flight.getArrivalTime(), flight.getStatus(),
					FlightRules.modelName(flight.getAircraft().getAircraftType()), cabins));
		}
		return result;
	}

	@Override
	public DtoSeatMap getSeatMap(String flightNo, LocalDate depDate) {
		Optional<Flight> optional = flightRepository.findDetailed(flightNo, depDate);
		if (optional.isEmpty()) {
			throw ApiException.notFound("Flight " + flightNo + " on " + depDate + " does not exist.");
		}
		Flight flight = optional.get();
		String typeCode = flight.getAircraft().getAircraftType().getTypeCode();

		Set<SeatId> taken = new HashSet<>();
		for (Ticket t : ticketRepository.findSeated(flightNo, depDate, TicketStatus.CANCELLED)) {
			taken.add(t.getSeat().getId());
		}

		// Cabins in the order they appear on the plane (Business rows first)
		Map<String, DtoSeatMap.Cabin> cabins = new LinkedHashMap<>();
		List<DtoSeatMap.Seat> seats = new ArrayList<>();
		for (Seat seat : seatRepository.findSeatMap(typeCode)) {
			String cabinCode = seat.getCabinClass().getCabinCode();
			cabins.putIfAbsent(cabinCode, new DtoSeatMap.Cabin(cabinCode, seat.getCabinClass().getName()));
			seats.add(new DtoSeatMap.Seat(seat.getId().getRowNo(), seat.getId().getColLetter(), cabinCode,
					!taken.contains(seat.getId())));
		}
		return new DtoSeatMap(flightNo, depDate, typeCode, FlightRules.modelName(flight.getAircraft().getAircraftType()),
				new ArrayList<>(cabins.values()), seats);
	}
}
