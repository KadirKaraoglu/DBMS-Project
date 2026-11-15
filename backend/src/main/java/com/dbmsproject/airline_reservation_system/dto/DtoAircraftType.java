package com.dbmsproject.airline_reservation_system.dto;

import java.util.Map;

// GET /admin/aircraft-types: read-only, with the number of seats per cabin
public record DtoAircraftType(String typeCode, String model, String manufacturer, Map<String, Long> seats) {
}
