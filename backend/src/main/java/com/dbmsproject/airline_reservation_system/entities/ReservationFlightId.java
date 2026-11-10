package com.dbmsproject.airline_reservation_system.entities;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Composite key of reservation_flight: (pnr, flight_no, dep_date)
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ReservationFlightId implements Serializable {

	@Column(name = "pnr")
	private String pnr;

	private FlightId flightId;
}
