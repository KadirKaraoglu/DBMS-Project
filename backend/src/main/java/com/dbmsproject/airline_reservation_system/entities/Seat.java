package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Weak entity of AircraftType: part of the key comes from the aircraft type
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "seat")
public class Seat {

	@EmbeddedId
	private SeatId id;

	// @MapsId: type_code is both part of the key and the foreign key to aircraft_type
	@MapsId("typeCode")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "type_code")
	private AircraftType aircraftType;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "cabin_code")
	private CabinClass cabinClass;
}
