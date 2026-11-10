package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "cabin_crew")
@PrimaryKeyJoinColumn(name = "employee_id")
public class CabinCrew extends CrewMember {

	@Enumerated(EnumType.STRING)
	@Column(name = "position")
	private CabinCrewPosition position;
}
