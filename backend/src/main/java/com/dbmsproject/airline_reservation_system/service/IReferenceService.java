package com.dbmsproject.airline_reservation_system.service;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoAirport;
import com.dbmsproject.airline_reservation_system.dto.DtoCabinClass;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraService;
import com.dbmsproject.airline_reservation_system.dto.DtoPopularRoute;

// Short public lists the search form and the booking steps need
public interface IReferenceService {

	List<DtoAirport> getAirports();

	List<DtoCabinClass> getCabinClasses();

	List<DtoExtraService> getExtraServices();

	List<DtoPopularRoute> getPopularRoutes();
}
