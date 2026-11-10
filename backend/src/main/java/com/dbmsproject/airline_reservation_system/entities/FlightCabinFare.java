package com.dbmsproject.airline_reservation_system.entities;

import java.math.BigDecimal;

import jakarta.persistence.Column;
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

// Offers (M:N between flight and cabin_class) with the fare as its attribute
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "flight_cabin_fare")
public class FlightCabinFare {

	@EmbeddedId
	private FlightCabinFareId id;

	@MapsId("flightId")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns({
		@JoinColumn(name = "flight_no", referencedColumnName = "flight_no"),
		@JoinColumn(name = "dep_date", referencedColumnName = "dep_date")
	})
	private Flight flight;

	@MapsId("cabinCode")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "cabin_code")
	private CabinClass cabinClass;

	// Money is always BigDecimal, never double
	@Column(name = "fare")
	private BigDecimal fare;
}
