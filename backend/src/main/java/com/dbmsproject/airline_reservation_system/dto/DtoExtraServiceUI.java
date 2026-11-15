package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// POST and PUT /admin/extra-services. On PUT the code comes from the path and cannot change.
public record DtoExtraServiceUI(
		@Pattern(regexp = "[A-Za-z0-9]{2,10}", message = "Use 2 to 10 letters and digits, for example SEAT.") String code,
		@NotBlank(message = "Enter the name.") @Size(max = 100, message = "Use at most 100 characters.") String name,
		@NotNull(message = "Enter the price.") @DecimalMin(value = "0.00", message = "The price cannot be negative.")
		@Digits(integer = 8, fraction = 2, message = "Enter the price in dollars with at most 2 decimals.") BigDecimal unitPrice) {
}
