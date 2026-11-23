package com.dbmsproject.airline_reservation_system.dto;

import java.util.List;

import com.dbmsproject.airline_reservation_system.entities.CabinCrewPosition;
import com.dbmsproject.airline_reservation_system.entities.PilotRank;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// POST /admin/crew and PUT /admin/crew/{employeeId}. A pilot needs licenseNo, rank and qualifiedTypes;
// cabin crew needs position. The service checks the fields of the kind.
public record DtoCrewUI(
		@NotNull(message = "Choose pilot or cabin crew.") DtoCrew.Kind kind,
		@NotBlank(message = "Enter the first name.") @Size(max = 50, message = "Use at most 50 characters.") @Pattern(regexp = InputPatterns.NAME, message = InputPatterns.NAME_MESSAGE) String firstName,
		@NotBlank(message = "Enter the last name.") @Size(max = 50, message = "Use at most 50 characters.") @Pattern(regexp = InputPatterns.NAME, message = InputPatterns.NAME_MESSAGE) String lastName,
		@Size(max = 30, message = "Use at most 30 characters.") String licenseNo,
		PilotRank rank,
		List<String> qualifiedTypes,
		CabinCrewPosition position) {
}
