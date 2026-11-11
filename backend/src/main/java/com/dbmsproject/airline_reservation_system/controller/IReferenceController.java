package com.dbmsproject.airline_reservation_system.controller;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoAirport;
import com.dbmsproject.airline_reservation_system.dto.DtoCabinClass;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraService;
import com.dbmsproject.airline_reservation_system.dto.DtoPopularRoute;

public interface IReferenceController {

	List<DtoAirport> getAirports();

	List<DtoCabinClass> getCabinClasses();

	List<DtoExtraService> getExtraServices();

	List<DtoPopularRoute> getPopularRoutes();
}
