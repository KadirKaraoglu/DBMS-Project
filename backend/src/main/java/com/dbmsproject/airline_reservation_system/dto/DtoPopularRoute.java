package com.dbmsproject.airline_reservation_system.dto;

// Filled straight from the query in IRouteRepository.findPopular
public record DtoPopularRoute(String from, String fromCity, String to, String toCity, long ticketsSold) {
}
