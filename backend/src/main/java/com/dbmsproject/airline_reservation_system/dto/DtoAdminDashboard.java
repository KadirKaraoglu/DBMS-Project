package com.dbmsproject.airline_reservation_system.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;

// GET /admin/dashboard
public record DtoAdminDashboard(LocalDate today, int flightsToday, int delayedToday, int cancelledToday,
		int bookingsToday, int pendingToday, BigDecimal revenueLast7Days, long failedEmails,
		List<DtoAdminFlightRow> todayFlights, List<RevenueDay> revenueByDay, List<LatestBooking> latestBookings) {

	public record RevenueDay(LocalDate date, int bookings, BigDecimal revenue) {
	}

	public record LatestBooking(String pnr, String email, String from, String to, ReservationStatus status,
			LocalDateTime createdAt) {
	}
}
