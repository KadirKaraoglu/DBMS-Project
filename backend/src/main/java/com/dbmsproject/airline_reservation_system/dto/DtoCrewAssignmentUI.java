package com.dbmsproject.airline_reservation_system.dto;

import com.dbmsproject.airline_reservation_system.entities.DutyRole;

import jakarta.validation.constraints.NotNull;

// POST /admin/flights/{flightNo}/{depDate}/crew
public record DtoCrewAssignmentUI(
		@NotNull(message = "Choose the crew member.") Long employeeId,
		@NotNull(message = "Choose the duty role.") DutyRole dutyRole) {
}
