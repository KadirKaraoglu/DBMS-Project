package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;

// POST and PUT /admin/aircraft. On PUT the registration comes from the path and cannot change.
public record DtoAircraftUI(
		@Pattern(regexp = "[A-Za-z0-9]{2,10}", message = "Use 2 to 10 letters and digits, for example N313SH.") String regNo,
		@NotBlank(message = "Choose the aircraft type.") String typeCode,
		@NotNull(message = "Enter the date it entered service.") @PastOrPresent(message = "The date cannot be in the future.") LocalDate inServiceSince) {
}
