package com.dbmsproject.airline_reservation_system.controller.impl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IFlightController;
import com.dbmsproject.airline_reservation_system.dto.DtoFlightOption;
import com.dbmsproject.airline_reservation_system.dto.DtoSeatMap;
import com.dbmsproject.airline_reservation_system.service.IFlightService;

@RestController
@RequestMapping("/api/flights")
public class FlightControllerImpl implements IFlightController {

	private final IFlightService flightService;

	@Autowired
	public FlightControllerImpl(IFlightService flightService) {
		this.flightService = flightService;
	}

	// Public. /api/flights/search?from=IAH&to=DFW&date=2026-11-20&passengers=2
	@Override
	@GetMapping("/search")
	public List<DtoFlightOption> search(@RequestParam String from, @RequestParam String to,
			@RequestParam LocalDate date, @RequestParam(defaultValue = "1") int passengers,
			@RequestParam(required = false) LocalDateTime departAfter) {
		return flightService.search(from, to, date, passengers, departAfter);
	}

	// Signed-in users only (booking and seat change)
	@Override
	@GetMapping("/{flightNo}/{depDate}/seats")
	public DtoSeatMap getSeatMap(@PathVariable String flightNo, @PathVariable LocalDate depDate) {
		return flightService.getSeatMap(flightNo, depDate);
	}
}
