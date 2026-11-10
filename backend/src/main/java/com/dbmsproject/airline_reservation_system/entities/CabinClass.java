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
@Table(name = "cabin_class")
public class CabinClass {

	@Id
	@Column(name = "cabin_code")
	private String cabinCode;

	@Column(name = "name")
	private String name;
}
