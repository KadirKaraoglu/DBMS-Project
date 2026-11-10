package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Includes (M:N between reservation and flight): a round trip has two rows
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "reservation_flight")
public class ReservationFlight {

	@EmbeddedId
	private ReservationFlightId id;

	@MapsId("pnr")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "pnr")
	private Reservation reservation;

	@MapsId("flightId")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns({
		@JoinColumn(name = "flight_no", referencedColumnName = "flight_no"),
		@JoinColumn(name = "dep_date", referencedColumnName = "dep_date")
	})
	private Flight flight;
}
