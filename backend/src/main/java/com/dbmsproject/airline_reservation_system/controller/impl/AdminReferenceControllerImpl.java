package com.dbmsproject.airline_reservation_system.controller.impl;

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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IAdminReferenceController;
import com.dbmsproject.airline_reservation_system.dto.DtoAircraft;
import com.dbmsproject.airline_reservation_system.dto.DtoAircraftType;
import com.dbmsproject.airline_reservation_system.dto.DtoAircraftUI;
import com.dbmsproject.airline_reservation_system.dto.DtoAirport;
import com.dbmsproject.airline_reservation_system.dto.DtoAirportUI;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraService;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraServiceUI;
import com.dbmsproject.airline_reservation_system.dto.DtoRoute;
import com.dbmsproject.airline_reservation_system.dto.DtoRouteUI;
import com.dbmsproject.airline_reservation_system.service.IAdminReferenceService;

import jakarta.validation.Valid;

// Admin only: SecurityConfig lets only the ADMIN role reach /api/admin/**
@RestController
@RequestMapping("/api/admin")
public class AdminReferenceControllerImpl implements IAdminReferenceController {

	private final IAdminReferenceService service;

	@Autowired
	public AdminReferenceControllerImpl(IAdminReferenceService service) {
		this.service = service;
	}

	@Override
	@GetMapping("/airports")
	public List<DtoAirport> listAirports() {
		return service.listAirports();
	}

	@Override
	@PostMapping("/airports")
	@ResponseStatus(HttpStatus.CREATED)
	public DtoAirport createAirport(@Valid @RequestBody DtoAirportUI request) {
		return service.createAirport(request);
	}

	@Override
	@PutMapping("/airports/{code}")
	public DtoAirport updateAirport(@PathVariable String code, @Valid @RequestBody DtoAirportUI request) {
		return service.updateAirport(code, request);
	}

	@Override
	@DeleteMapping("/airports/{code}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteAirport(@PathVariable String code) {
		service.deleteAirport(code);
	}

	@Override
	@GetMapping("/routes")
	public List<DtoRoute> listRoutes() {
		return service.listRoutes();
	}

	@Override
	@PostMapping("/routes")
	@ResponseStatus(HttpStatus.CREATED)
	public DtoRoute createRoute(@Valid @RequestBody DtoRouteUI request) {
		return service.createRoute(request);
	}

	@Override
	@PutMapping("/routes/{flightNo}")
	public DtoRoute updateRoute(@PathVariable String flightNo, @Valid @RequestBody DtoRouteUI request) {
		return service.updateRoute(flightNo, request);
	}

	@Override
	@DeleteMapping("/routes/{flightNo}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteRoute(@PathVariable String flightNo) {
		service.deleteRoute(flightNo);
	}

	@Override
	@GetMapping("/aircraft-types")
	public List<DtoAircraftType> listAircraftTypes() {
		return service.listAircraftTypes();
	}

	@Override
	@GetMapping("/aircraft")
	public List<DtoAircraft> listAircraft() {
		return service.listAircraft();
	}

	@Override
	@PostMapping("/aircraft")
	@ResponseStatus(HttpStatus.CREATED)
	public DtoAircraft createAircraft(@Valid @RequestBody DtoAircraftUI request) {
		return service.createAircraft(request);
	}

	@Override
	@PutMapping("/aircraft/{regNo}")
	public DtoAircraft updateAircraft(@PathVariable String regNo, @Valid @RequestBody DtoAircraftUI request) {
		return service.updateAircraft(regNo, request);
	}

	@Override
	@DeleteMapping("/aircraft/{regNo}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteAircraft(@PathVariable String regNo) {
		service.deleteAircraft(regNo);
	}

	@Override
	@GetMapping("/extra-services")
	public List<DtoExtraService> listExtraServices() {
		return service.listExtraServices();
	}

	@Override
	@PostMapping("/extra-services")
	@ResponseStatus(HttpStatus.CREATED)
	public DtoExtraService createExtraService(@Valid @RequestBody DtoExtraServiceUI request) {
		return service.createExtraService(request);
	}

	@Override
	@PutMapping("/extra-services/{code}")
	public DtoExtraService updateExtraService(@PathVariable String code, @Valid @RequestBody DtoExtraServiceUI request) {
		return service.updateExtraService(code, request);
	}

	@Override
	@DeleteMapping("/extra-services/{code}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteExtraService(@PathVariable String code) {
		service.deleteExtraService(code);
	}
}
