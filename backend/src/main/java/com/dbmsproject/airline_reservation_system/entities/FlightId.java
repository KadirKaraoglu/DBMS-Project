package com.dbmsproject.airline_reservation_system.entities;

import java.io.Serializable;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Composite key of flight: (flight_no, dep_date)
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class FlightId implements Serializable {

	@Column(name = "flight_no")
	private String flightNo;

	@Column(name = "dep_date")
	private LocalDate depDate;
}
