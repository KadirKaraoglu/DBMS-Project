package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// The account holder's own passenger details (profile page)
public record DtoPassengerUI(
		@NotBlank(message = "Enter the first name.") @Size(max = 50, message = "Use at most 50 characters.") @Pattern(regexp = InputPatterns.NAME, message = InputPatterns.NAME_MESSAGE) String firstName,
		@NotBlank(message = "Enter the last name.") @Size(max = 50, message = "Use at most 50 characters.") @Pattern(regexp = InputPatterns.NAME, message = InputPatterns.NAME_MESSAGE) String lastName,
		@NotNull(message = "Enter the date of birth.") @Past(message = "The date of birth must be in the past.") LocalDate dateOfBirth,
		@Size(max = 20, message = "Use at most 20 characters.") @Pattern(regexp = InputPatterns.PHONE, message = InputPatterns.PHONE_MESSAGE) String phone) {
}
