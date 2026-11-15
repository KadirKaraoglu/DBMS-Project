package com.dbmsproject.airline_reservation_system.controller.impl;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IAdminCrewController;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoCrew;
import com.dbmsproject.airline_reservation_system.dto.DtoCrewAssignmentUI;
import com.dbmsproject.airline_reservation_system.dto.DtoCrewUI;
import com.dbmsproject.airline_reservation_system.entities.DutyRole;
import com.dbmsproject.airline_reservation_system.service.IAdminCrewService;

import jakarta.validation.Valid;

// Admin only: SecurityConfig lets only the ADMIN role reach /api/admin/**
@RestController
@RequestMapping("/api/admin")
public class AdminCrewControllerImpl implements IAdminCrewController {

	private final IAdminCrewService service;

	@Autowired
	public AdminCrewControllerImpl(IAdminCrewService service) {
		this.service = service;
	}

	@Override
	@GetMapping("/crew")
	public List<DtoCrew> list() {
		return service.list();
	}

	@Override
	@PostMapping("/crew")
	@ResponseStatus(HttpStatus.CREATED)
	public DtoCrew create(@Valid @RequestBody DtoCrewUI request) {
		return service.create(request);
	}

	@Override
	@PutMapping("/crew/{employeeId}")
	public DtoCrew update(@PathVariable Long employeeId, @Valid @RequestBody DtoCrewUI request) {
		return service.update(employeeId, request);
	}

	@Override
	@DeleteMapping("/crew/{employeeId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long employeeId) {
		service.delete(employeeId);
	}

	@Override
	@GetMapping("/flights/{flightNo}/{depDate}/available-crew")
	public List<DtoCrew> available(@PathVariable String flightNo, @PathVariable LocalDate depDate,
			@RequestParam DutyRole dutyRole) {
		return service.available(flightNo, depDate, dutyRole);
	}

	@Override
	@PostMapping("/flights/{flightNo}/{depDate}/crew")
	@ResponseStatus(HttpStatus.CREATED)
	public DtoAdminFlight assign(@PathVariable String flightNo, @PathVariable LocalDate depDate,
			@Valid @RequestBody DtoCrewAssignmentUI request) {
		return service.assign(flightNo, depDate, request);
	}

	@Override
	@DeleteMapping("/flights/{flightNo}/{depDate}/crew/{employeeId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unassign(@PathVariable String flightNo, @PathVariable LocalDate depDate, @PathVariable Long employeeId) {
		service.unassign(flightNo, depDate, employeeId);
	}
}
