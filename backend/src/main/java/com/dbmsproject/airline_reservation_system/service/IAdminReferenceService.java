package com.dbmsproject.airline_reservation_system.service;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoAircraft;
import com.dbmsproject.airline_reservation_system.dto.DtoAircraftType;
import com.dbmsproject.airline_reservation_system.dto.DtoAircraftUI;
import com.dbmsproject.airline_reservation_system.dto.DtoAirport;
import com.dbmsproject.airline_reservation_system.dto.DtoAirportUI;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraService;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraServiceUI;
import com.dbmsproject.airline_reservation_system.dto.DtoRoute;
import com.dbmsproject.airline_reservation_system.dto.DtoRouteUI;

// Admin: airports, routes, aircraft types, aircraft and extra services (F9)
public interface IAdminReferenceService {

	List<DtoAirport> listAirports();

	DtoAirport createAirport(DtoAirportUI request);

	DtoAirport updateAirport(String code, DtoAirportUI request);

	void deleteAirport(String code);

	List<DtoRoute> listRoutes();

	DtoRoute createRoute(DtoRouteUI request);

	DtoRoute updateRoute(String flightNo, DtoRouteUI request);

	void deleteRoute(String flightNo);

	List<DtoAircraftType> listAircraftTypes();

	List<DtoAircraft> listAircraft();

	DtoAircraft createAircraft(DtoAircraftUI request);

	DtoAircraft updateAircraft(String regNo, DtoAircraftUI request);

	void deleteAircraft(String regNo);

	List<DtoExtraService> listExtraServices();

	DtoExtraService createExtraService(DtoExtraServiceUI request);

	DtoExtraService updateExtraService(String code, DtoExtraServiceUI request);

	void deleteExtraService(String code);
}
