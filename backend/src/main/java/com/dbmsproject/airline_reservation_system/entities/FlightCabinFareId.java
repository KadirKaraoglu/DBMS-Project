package com.dbmsproject.airline_reservation_system.entities;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Composite key of flight_cabin_fare: (flight_no, dep_date, cabin_code)
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class FlightCabinFareId implements Serializable {

	private FlightId flightId;

	@Column(name = "cabin_code")
	private String cabinCode;
}
