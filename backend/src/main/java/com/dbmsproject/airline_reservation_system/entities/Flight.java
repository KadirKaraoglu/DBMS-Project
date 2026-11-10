package com.dbmsproject.airline_reservation_system.entities;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Weak entity of Route: one flight_no flies once a day
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "flight")
public class Flight {

	@EmbeddedId
	private FlightId id;

	@MapsId("flightNo")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "flight_no")
	private Route route;

	@Column(name = "departure_time")
	private LocalDateTime departureTime;

	@Column(name = "arrival_time")
	private LocalDateTime arrivalTime;

	@Enumerated(EnumType.STRING)
	@Column(name = "status")
	private FlightStatus status = FlightStatus.SCHEDULED;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "reg_no")
	private Aircraft aircraft;
}
