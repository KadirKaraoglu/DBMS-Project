package com.dbmsproject.airline_reservation_system.entities;

import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "pilot")
@PrimaryKeyJoinColumn(name = "employee_id")
public class Pilot extends CrewMember {

	@Column(name = "license_no")
	private String licenseNo;

	// The ERD attribute "rank"; RANK is a reserved word in MySQL
	@Enumerated(EnumType.STRING)
	@Column(name = "pilot_rank")
	private PilotRank pilotRank;

	// Qualified for (M:N without attributes): a join table is enough, no entity needed
	@ManyToMany
	@JoinTable(name = "pilot_qualification",
			joinColumns = @JoinColumn(name = "employee_id"),
			inverseJoinColumns = @JoinColumn(name = "type_code"))
	private Set<AircraftType> qualifications = new HashSet<>();
}
