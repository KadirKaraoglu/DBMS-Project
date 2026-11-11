package com.dbmsproject.airline_reservation_system.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoFlightOption;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatMap;

public interface IFlightController {

	List<DtoFlightOption> search(String from, String to, LocalDate date, int passengers, LocalDateTime departAfter);

	DtoSeatMap getSeatMap(String flightNo, LocalDate depDate);
}
