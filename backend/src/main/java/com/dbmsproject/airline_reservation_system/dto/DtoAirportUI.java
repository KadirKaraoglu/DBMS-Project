package com.dbmsproject.airline_reservation_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// POST and PUT /admin/airports. On PUT the code comes from the path and cannot change.
public record DtoAirportUI(
		@Pattern(regexp = "[A-Za-z]{3}", message = "Use the 3-letter airport code, for example MSY.") String code,
		@NotBlank(message = "Enter the airport name.") @Size(max = 100, message = "Use at most 100 characters.") String name,
		@NotBlank(message = "Enter the city.") @Size(max = 100, message = "Use at most 100 characters.") String city,
		@NotBlank(message = "Enter the country.") @Size(max = 100, message = "Use at most 100 characters.") String country) {
}
