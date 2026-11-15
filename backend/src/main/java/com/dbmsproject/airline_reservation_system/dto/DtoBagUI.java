package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;

import com.dbmsproject.airline_reservation_system.entities.BagType;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// POST /tickets/{ticketNo}/bags. Over the weight limit is a business rule (409 BAG_TOO_HEAVY), not a form error.
public record DtoBagUI(
		@NotNull(message = "Choose the bag type.") BagType bagType,
		@NotNull(message = "Enter the weight.") @Positive(message = "The weight must be more than 0 kg.")
		@Digits(integer = 3, fraction = 2, message = "Enter the weight in kg with at most 2 decimals.") BigDecimal weightKg) {
}
