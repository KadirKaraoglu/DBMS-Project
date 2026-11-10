package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Assigned to (M:N between flight and crew_member) with dutyRole as its attribute,
// so unlike pilot_qualification it needs its own entity
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "flight_crew_assignment")
public class FlightCrewAssignment {

	@EmbeddedId
	private FlightCrewAssignmentId id;

	@MapsId("flightId")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumns({
		@JoinColumn(name = "flight_no", referencedColumnName = "flight_no"),
		@JoinColumn(name = "dep_date", referencedColumnName = "dep_date")
	})
	private Flight flight;

	@MapsId("employeeId")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "employee_id")
	private CrewMember crewMember;

	@Enumerated(EnumType.STRING)
	@Column(name = "duty_role")
	private DutyRole dutyRole;
}
