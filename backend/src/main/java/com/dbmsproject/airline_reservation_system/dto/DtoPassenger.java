package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;

import com.dbmsproject.airline_reservation_system.entities.Passenger;

public record DtoPassenger(Long passengerId, String firstName, String lastName, LocalDate dateOfBirth, String email,
		String phone) {

	public static DtoPassenger of(Passenger p) {
		return new DtoPassenger(p.getPassengerId(), p.getFirstName(), p.getLastName(), p.getDateOfBirth(), p.getEmail(),
				p.getPhone());
	}
}
