package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;

import com.dbmsproject.airline_reservation_system.entities.ExtraService;

public record DtoExtraService(String code, String name, BigDecimal unitPrice) {

	public static DtoExtraService of(ExtraService e) {
		return new DtoExtraService(e.getServiceCode(), e.getName(), e.getUnitPrice());
	}
}
