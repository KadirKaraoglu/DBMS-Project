package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;

// GET /me/loyalty/flights: one flight that earned miles
public record DtoLoyaltyFlight(String flightNo, LocalDate depDate, String from, String to, int miles) {
}
