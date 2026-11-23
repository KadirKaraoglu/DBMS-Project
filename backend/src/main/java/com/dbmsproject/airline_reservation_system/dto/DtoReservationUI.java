package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDate;
import java.util.List;

import com.dbmsproject.airline_reservation_system.entities.TripType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// POST /reservations, sent at the Review step. Prices are never sent: the server calculates them.
public record DtoReservationUI(
		@NotNull(message = "Choose one way or round trip.") TripType tripType,
		@NotEmpty(message = "Choose a flight.") @Valid List<FlightRef> flights,
		@NotEmpty(message = "Add at least one passenger.") @Valid List<PassengerUI> passengers) {

	public record FlightRef(
			@NotBlank(message = "Flight number is missing.") String flightNo,
			@NotNull(message = "Flight date is missing.") LocalDate depDate) {
	}

	// Either passengerId (someone from GET /me/passengers) or the details of a new passenger
	public record PassengerUI(
			Long passengerId,
			@Size(max = 50, message = "Use at most 50 characters.") @Pattern(regexp = InputPatterns.NAME, message = InputPatterns.NAME_MESSAGE) String firstName,
			@Size(max = 50, message = "Use at most 50 characters.") @Pattern(regexp = InputPatterns.NAME, message = InputPatterns.NAME_MESSAGE) String lastName,
			@Past(message = "The date of birth must be in the past.") LocalDate dateOfBirth,
			@Email(message = "Enter a valid email.") @Size(max = 255, message = "Email is too long.") String email,
			@Size(max = 20, message = "Use at most 20 characters.") @Pattern(regexp = InputPatterns.PHONE, message = InputPatterns.PHONE_MESSAGE) String phone,
			@NotEmpty(message = "Pick a seat for every passenger.") @Valid List<SeatUI> seats,
			@Valid List<ExtraUI> extras) {
	}

	public record SeatUI(
			@NotBlank(message = "Flight number is missing.") String flightNo,
			@NotNull(message = "Flight date is missing.") LocalDate depDate,
			@NotNull(message = "Seat row is missing.") @Min(value = 1, message = "Seat row is not valid.") Integer row,
			@NotBlank(message = "Seat letter is missing.") @Size(min = 1, max = 1, message = "Seat letter is not valid.") String letter) {
	}

	public record ExtraUI(
			@NotBlank(message = "Flight number is missing.") String flightNo,
			@NotNull(message = "Flight date is missing.") LocalDate depDate,
			@NotBlank(message = "Extra service is missing.") String serviceCode,
			@NotNull(message = "Quantity is missing.") @Min(value = 1, message = "Quantity must be 1 to 9.") @Max(value = 9, message = "Quantity must be 1 to 9.") Integer quantity) {
	}
}
