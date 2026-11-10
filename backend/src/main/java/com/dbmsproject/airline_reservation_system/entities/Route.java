package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "route")
public class Route {

	@Id
	@Column(name = "flight_no")
	private String flightNo;

	@Column(name = "distance_miles")
	private Integer distanceMiles;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "departure_airport")
	private Airport departureAirport;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "arrival_airport")
	private Airport arrivalAirport;
}
