package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "aircraft_type")
public class AircraftType {

	@Id
	@Column(name = "type_code")
	private String typeCode;

	@Column(name = "model")
	private String model;

	@Column(name = "manufacturer")
	private String manufacturer;
}
