package com.dbmsproject.airline_reservation_system.controller;

import java.time.LocalDate;
import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlightRow;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlightUI;
import com.dbmsproject.airline_reservation_system.dto.DtoFlightStatusUI;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;

public interface IAdminFlightController {

	List<DtoAdminFlightRow> list(LocalDate date, String flightNo, FlightStatus status);

	DtoAdminFlight get(String flightNo, LocalDate depDate);

	DtoAdminFlight create(DtoAdminFlightUI request);

	DtoAdminFlight update(String flightNo, LocalDate depDate, DtoAdminFlightUI request);

	DtoAdminFlight changeStatus(String flightNo, LocalDate depDate, DtoFlightStatusUI request);
}
