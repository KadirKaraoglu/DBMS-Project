package com.dbmsproject.airline_reservation_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// currentPassword is checked in the service: Google-only accounts have none
public record DtoPasswordUI(
		String currentPassword,
		@NotBlank(message = "Enter a new password.") @Size(max = 72, message = "Use at most 72 characters.")
		@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$", message = "Use at least 8 characters with a letter and a digit.") String newPassword) {
}
