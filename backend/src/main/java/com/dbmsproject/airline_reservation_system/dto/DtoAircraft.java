package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;

import com.dbmsproject.airline_reservation_system.entities.Aircraft;

public record DtoAircraft(String regNo, String typeCode, LocalDate inServiceSince) {

	public static DtoAircraft of(Aircraft a) {
		return new DtoAircraft(a.getRegNo(), a.getAircraftType().getTypeCode(), a.getInServiceSince());
	}
}
