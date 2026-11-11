package com.dbmsproject.airline_reservation_system.controller.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IReservationController;
import com.dbmsproject.airline_reservation_system.dto.DtoPaymentResult;
import com.dbmsproject.airline_reservation_system.dto.DtoPaymentUI;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationSummary;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationUI;
import com.dbmsproject.airline_reservation_system.service.IReservationService;

import jakarta.validation.Valid;

// Signed-in users only; a customer only ever reaches their own bookings
@RestController
@RequestMapping("/api/reservations")
public class ReservationControllerImpl implements IReservationController {

	private final IReservationService reservationService;

	@Autowired
	public ReservationControllerImpl(IReservationService reservationService) {
		this.reservationService = reservationService;
	}

	@Override
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public DtoReservation create(@AuthenticationPrincipal Long userId, @Valid @RequestBody DtoReservationUI request) {
		return reservationService.create(userId, request);
	}

	@Override
	@GetMapping
	public List<DtoReservationSummary> list(@AuthenticationPrincipal Long userId,
			@RequestParam(defaultValue = "upcoming") String tab) {
		return reservationService.list(userId, tab);
	}

	@Override
	@GetMapping("/{pnr}")
	public DtoReservation get(@AuthenticationPrincipal Long userId, @PathVariable String pnr) {
		return reservationService.get(userId, pnr);
	}

	@Override
	@PostMapping("/{pnr}/payments")
	public DtoPaymentResult pay(@AuthenticationPrincipal Long userId, @PathVariable String pnr,
			@Valid @RequestBody DtoPaymentUI request) {
		return reservationService.pay(userId, pnr, request);
	}

	@Override
	@PostMapping("/{pnr}/cancel")
	public DtoReservation cancel(@AuthenticationPrincipal Long userId, @PathVariable String pnr) {
		return reservationService.cancel(userId, pnr);
	}
}
