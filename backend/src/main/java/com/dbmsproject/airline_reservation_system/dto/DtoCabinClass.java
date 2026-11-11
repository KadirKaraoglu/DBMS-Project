package com.dbmsproject.airline_reservation_system.dto;

import com.dbmsproject.airline_reservation_system.entities.CabinClass;

public record DtoCabinClass(String code, String name) {

	public static DtoCabinClass of(CabinClass c) {
		return new DtoCabinClass(c.getCabinCode(), c.getName());
	}
}
