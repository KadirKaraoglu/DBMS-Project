package com.dbmsproject.airline_reservation_system.dto;

import com.dbmsproject.airline_reservation_system.entities.Airport;

public record DtoAirport(String code, String name, String city, String country) {

	public static DtoAirport of(Airport a) {
		return new DtoAirport(a.getAirportCode(), a.getName(), a.getCity(), a.getCountry());
	}
}
