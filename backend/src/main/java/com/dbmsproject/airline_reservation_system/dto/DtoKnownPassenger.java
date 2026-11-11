package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;

import com.dbmsproject.airline_reservation_system.entities.Passenger;

// GET /me/passengers: people the user can add to a booking with one click
public record DtoKnownPassenger(Long passengerId, String firstName, String lastName, LocalDate dateOfBirth,
		String email, String phone, boolean isAccountHolder) {

	public static DtoKnownPassenger of(Passenger p, boolean isAccountHolder) {
		return new DtoKnownPassenger(p.getPassengerId(), p.getFirstName(), p.getLastName(), p.getDateOfBirth(),
				p.getEmail(), p.getPhone(), isAccountHolder);
	}
}
