package com.dbmsproject.airline_reservation_system.controller.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IReferenceController;
import com.dbmsproject.airline_reservation_system.dto.DtoAirport;
import com.dbmsproject.airline_reservation_system.dto.DtoCabinClass;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraService;
import com.dbmsproject.airline_reservation_system.dto.DtoPopularRoute;
import com.dbmsproject.airline_reservation_system.service.IReferenceService;

// Public: no token needed
@RestController
@RequestMapping("/api")
public class ReferenceControllerImpl implements IReferenceController {

	private final IReferenceService referenceService;

	@Autowired
	public ReferenceControllerImpl(IReferenceService referenceService) {
		this.referenceService = referenceService;
	}

	@Override
	@GetMapping("/airports")
	public List<DtoAirport> getAirports() {
		return referenceService.getAirports();
	}

	@Override
	@GetMapping("/cabin-classes")
	public List<DtoCabinClass> getCabinClasses() {
		return referenceService.getCabinClasses();
	}

	@Override
	@GetMapping("/extra-services")
	public List<DtoExtraService> getExtraServices() {
		return referenceService.getExtraServices();
	}

	@Override
	@GetMapping("/routes/popular")
	public List<DtoPopularRoute> getPopularRoutes() {
		return referenceService.getPopularRoutes();
	}
}
