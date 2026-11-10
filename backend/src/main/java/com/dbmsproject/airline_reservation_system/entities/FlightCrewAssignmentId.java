package com.dbmsproject.airline_reservation_system.entities;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Composite key of flight_crew_assignment: (flight_no, dep_date, employee_id)
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class FlightCrewAssignmentId implements Serializable {

	private FlightId flightId;

	@Column(name = "employee_id")
	private Long employeeId;
}
