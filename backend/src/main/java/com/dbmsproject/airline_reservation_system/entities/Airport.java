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
@Table(name = "airport")
public class Airport {

	@Id
	@Column(name = "airport_code")
	private String airportCode;

	@Column(name = "name")
	private String name;

	@Column(name = "city")
	private String city;

	@Column(name = "country")
	private String country;
}
