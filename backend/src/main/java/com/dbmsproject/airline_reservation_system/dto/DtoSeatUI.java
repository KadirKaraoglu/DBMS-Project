package com.dbmsproject.airline_reservation_system.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// PUT /tickets/{ticketNo}/seat: the new seat during check-in
public record DtoSeatUI(
		@NotNull(message = "Seat row is missing.") @Min(value = 1, message = "Seat row is not valid.") Integer row,
		@NotBlank(message = "Seat letter is missing.") @Size(min = 1, max = 1, message = "Seat letter is not valid.") String letter) {
}
