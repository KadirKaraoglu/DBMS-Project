package com.dbmsproject.airline_reservation_system.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

// GET /admin/reservations: the My Trips row, its fields at the top level of the JSON, plus the account email
public record DtoAdminReservationRow(@JsonUnwrapped DtoReservationSummary summary, String email) {
}
