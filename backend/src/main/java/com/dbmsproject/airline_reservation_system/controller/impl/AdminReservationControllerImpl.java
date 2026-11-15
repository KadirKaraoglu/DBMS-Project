package com.dbmsproject.airline_reservation_system.controller.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IAdminReservationController;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminDashboard;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminEmail;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminReservationRow;
import com.dbmsproject.airline_reservation_system.entities.DeliveryStatus;
import com.dbmsproject.airline_reservation_system.service.IAdminDashboardService;
import com.dbmsproject.airline_reservation_system.service.IAdminReservationService;

// Admin only: SecurityConfig lets only the ADMIN role reach /api/admin/**
@RestController
@RequestMapping("/api/admin")
public class AdminReservationControllerImpl implements IAdminReservationController {

	private final IAdminDashboardService dashboardService;
	private final IAdminReservationService reservationService;

	@Autowired
	public AdminReservationControllerImpl(IAdminDashboardService dashboardService,
			IAdminReservationService reservationService) {
		this.dashboardService = dashboardService;
		this.reservationService = reservationService;
	}

	@Override
	@GetMapping("/dashboard")
	public DtoAdminDashboard dashboard() {
		return dashboardService.get();
	}

	@Override
	@GetMapping("/reservations")
	public List<DtoAdminReservationRow> search(@RequestParam(required = false) String query) {
		return reservationService.search(query);
	}

	@Override
	@GetMapping("/reservations/{pnr}")
	public DtoAdminReservation get(@PathVariable String pnr) {
		return reservationService.get(pnr);
	}

	@Override
	@PostMapping("/reservations/{pnr}/cancel")
	public DtoAdminReservation cancel(@PathVariable String pnr) {
		return reservationService.cancel(pnr);
	}

	@Override
	@GetMapping("/emails")
	public List<DtoAdminEmail> emails(@RequestParam(required = false) DeliveryStatus status) {
		return reservationService.emails(status);
	}
}
