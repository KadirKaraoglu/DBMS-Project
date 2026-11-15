package com.dbmsproject.airline_reservation_system.controller.impl;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IAdminFlightController;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlightRow;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlightUI;
import com.dbmsproject.airline_reservation_system.dto.DtoFlightStatusUI;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;
import com.dbmsproject.airline_reservation_system.service.IAdminFlightService;

import jakarta.validation.Valid;

// Admin only: SecurityConfig lets only the ADMIN role reach /api/admin/**
@RestController
@RequestMapping("/api/admin/flights")
public class AdminFlightControllerImpl implements IAdminFlightController {

	private final IAdminFlightService service;

	@Autowired
	public AdminFlightControllerImpl(IAdminFlightService service) {
		this.service = service;
	}

	@Override
	@GetMapping
	public List<DtoAdminFlightRow> list(@RequestParam(required = false) LocalDate date,
			@RequestParam(required = false) String flightNo, @RequestParam(required = false) FlightStatus status) {
		return service.list(date, flightNo, status);
	}

	@Override
	@GetMapping("/{flightNo}/{depDate}")
	public DtoAdminFlight get(@PathVariable String flightNo, @PathVariable LocalDate depDate) {
		return service.get(flightNo, depDate);
	}

	@Override
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public DtoAdminFlight create(@Valid @RequestBody DtoAdminFlightUI request) {
		return service.create(request);
	}

	@Override
	@PutMapping("/{flightNo}/{depDate}")
	public DtoAdminFlight update(@PathVariable String flightNo, @PathVariable LocalDate depDate,
			@Valid @RequestBody DtoAdminFlightUI request) {
		return service.update(flightNo, depDate, request);
	}

	@Override
	@PostMapping("/{flightNo}/{depDate}/status")
	public DtoAdminFlight changeStatus(@PathVariable String flightNo, @PathVariable LocalDate depDate,
			@Valid @RequestBody DtoFlightStatusUI request) {
		return service.changeStatus(flightNo, depDate, request);
	}
}
