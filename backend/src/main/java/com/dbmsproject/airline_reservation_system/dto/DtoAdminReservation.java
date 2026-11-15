package com.dbmsproject.airline_reservation_system.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

// GET /admin/reservations/{pnr}: the customer's booking detail, its fields at the top level, plus the account email
public record DtoAdminReservation(@JsonUnwrapped DtoReservation reservation, String email) {
}
