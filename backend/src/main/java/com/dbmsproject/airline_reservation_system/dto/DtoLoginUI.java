package com.dbmsproject.airline_reservation_system.dto;

import jakarta.validation.constraints.NotBlank;

public record DtoLoginUI(
		@NotBlank(message = "Enter your email.") String email,
		@NotBlank(message = "Enter your password.") String password) {
}
