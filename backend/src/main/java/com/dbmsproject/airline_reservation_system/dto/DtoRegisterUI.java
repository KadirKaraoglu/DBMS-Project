package com.dbmsproject.airline_reservation_system.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Sign-up form. BCrypt only reads the first 72 bytes, so longer passwords are refused.
public record DtoRegisterUI(
		@NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email.") @Size(max = 255, message = "Email is too long.") String email,
		@NotBlank(message = "Enter a password.") @Size(max = 72, message = "Use at most 72 characters.")
		@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,}$", message = "Use at least 8 characters with a letter and a digit.") String password) {
}
