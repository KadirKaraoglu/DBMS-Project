package com.dbmsproject.airline_reservation_system.entities;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Composite key of passenger_reservation: (pnr, passenger_id)
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class PassengerReservationId implements Serializable {

	@Column(name = "pnr")
	private String pnr;

	@Column(name = "passenger_id")
	private Long passengerId;
}
