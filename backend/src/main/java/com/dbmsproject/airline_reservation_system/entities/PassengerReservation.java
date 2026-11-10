package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Weak entity: Part of a Reservation, Refers to a Passenger.
// The "at most 9 passengers" rule is checked in the service layer.
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "passenger_reservation")
public class PassengerReservation {

	@EmbeddedId
	private PassengerReservationId id;

	@MapsId("pnr")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "pnr")
	private Reservation reservation;

	@MapsId("passengerId")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "passenger_id")
	private Passenger passenger;
}
