package com.dbmsproject.airline_reservation_system.dto;

import com.dbmsproject.airline_reservation_system.entities.Route;

// One route: a flight number flown in one direction
public record DtoRoute(String flightNo, String from, String to, int distanceMiles) {

	public static DtoRoute of(Route r) {
		return new DtoRoute(r.getFlightNo(), r.getDepartureAirport().getAirportCode(),
				r.getArrivalAirport().getAirportCode(), r.getDistanceMiles());
	}
}
