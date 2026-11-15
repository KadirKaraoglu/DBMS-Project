package com.dbmsproject.airline_reservation_system.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminDashboard;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlightRow;
import com.dbmsproject.airline_reservation_system.entities.DeliveryStatus;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;
import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.repository.IEmailNotificationRepository;
import com.dbmsproject.airline_reservation_system.repository.IPaymentRepository;
import com.dbmsproject.airline_reservation_system.repository.IReservationRepository;
import com.dbmsproject.airline_reservation_system.service.IAdminDashboardService;
import com.dbmsproject.airline_reservation_system.service.IAdminFlightService;

/**
 * Today's flights, today's bookings and the revenue of the last 7 days (today included).
 * Revenue = payments that are still SUCCEEDED, by the day they were paid (view v_daily_revenue): a
 * refund turns the payment into REFUNDED, so refunded money is not counted.
 */
@Service
public class AdminDashboardServiceImpl implements IAdminDashboardService {

	private static final int DAYS = 7;
	private static final int LATEST_BOOKINGS = 10;

	private final IAdminFlightService flightService;
	private final IReservationRepository reservationRepository;
	private final IPaymentRepository paymentRepository;
	private final IEmailNotificationRepository emailRepository;
	private final ReservationViewBuilder viewBuilder;
	private final Clock clock;

	@Autowired
	public AdminDashboardServiceImpl(IAdminFlightService flightService, IReservationRepository reservationRepository,
			IPaymentRepository paymentRepository, IEmailNotificationRepository emailRepository,
			ReservationViewBuilder viewBuilder, Clock clock) {
		this.flightService = flightService;
		this.reservationRepository = reservationRepository;
		this.paymentRepository = paymentRepository;
		this.emailRepository = emailRepository;
		this.viewBuilder = viewBuilder;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public DtoAdminDashboard get() {
		LocalDate today = TimeConfig.now(clock).toLocalDate();
		LocalDateTime firstDay = today.minusDays(DAYS - 1L).atStartOfDay();

		List<DtoAdminFlightRow> todayFlights = flightService.list(today, null, null);
		int delayed = (int) todayFlights.stream().filter(f -> f.status() == FlightStatus.DELAYED).count();
		int cancelled = (int) todayFlights.stream().filter(f -> f.status() == FlightStatus.CANCELLED).count();

		// Bookings and revenue per day, from two queries
		Map<LocalDate, Integer> bookingsByDay = new HashMap<>();
		int pendingToday = 0;
		for (Reservation r : reservationRepository.findByCreatedAtGreaterThanEqual(firstDay)) {
			LocalDate day = r.getCreatedAt().toLocalDate();
			bookingsByDay.merge(day, 1, Integer::sum);
			if (day.equals(today) && r.getStatus() == ReservationStatus.PENDING) {
				pendingToday++;
			}
		}
		// Revenue per day comes from the report view v_daily_revenue (V4), so the dashboard and the
		// SQL report count it the same way
		Map<LocalDate, BigDecimal> revenueByDay = new HashMap<>();
		for (Object[] row : paymentRepository.dailyRevenueSince(firstDay.toLocalDate())) {
			revenueByDay.put(toLocalDate(row[0]), (BigDecimal) row[1]);
		}
		List<DtoAdminDashboard.RevenueDay> days = new ArrayList<>();
		BigDecimal revenueTotal = BigDecimal.ZERO;
		for (LocalDate day = firstDay.toLocalDate(); !day.isAfter(today); day = day.plusDays(1)) {
			BigDecimal revenue = Formats.cents(revenueByDay.getOrDefault(day, BigDecimal.ZERO));
			days.add(new DtoAdminDashboard.RevenueDay(day, bookingsByDay.getOrDefault(day, 0), revenue));
			revenueTotal = revenueTotal.add(revenue);
		}

		// The newest bookings with their route (first flight)
		List<Reservation> latest = reservationRepository.findLatest(Limit.of(LATEST_BOOKINGS));
		Map<String, List<Flight>> flights = viewBuilder.flightsByPnr(latest.stream().map(Reservation::getPnr).toList());
		List<DtoAdminDashboard.LatestBooking> latestRows = new ArrayList<>();
		for (Reservation r : latest) {
			List<Flight> fs = flights.getOrDefault(r.getPnr(), List.of());
			String from = fs.isEmpty() ? null : fs.get(0).getRoute().getDepartureAirport().getAirportCode();
			String to = fs.isEmpty() ? null : fs.get(0).getRoute().getArrivalAirport().getAirportCode();
			latestRows.add(new DtoAdminDashboard.LatestBooking(r.getPnr(), r.getUser().getEmail(), from, to,
					r.getStatus(), r.getCreatedAt()));
		}

		return new DtoAdminDashboard(today, todayFlights.size(), delayed, cancelled, bookingsByDay.getOrDefault(today, 0),
				pendingToday, Formats.cents(revenueTotal), emailRepository.countByDeliveryStatus(DeliveryStatus.FAILED),
				todayFlights, days, latestRows);
	}

	/** A DATE column of a native query arrives as java.sql.Date or LocalDate, depending on the driver. */
	private static LocalDate toLocalDate(Object value) {
		return value instanceof java.sql.Date d ? d.toLocalDate() : (LocalDate) value;
	}
}
