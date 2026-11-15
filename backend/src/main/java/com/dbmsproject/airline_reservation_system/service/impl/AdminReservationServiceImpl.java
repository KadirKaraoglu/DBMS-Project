package com.dbmsproject.airline_reservation_system.service.impl;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.config.TimeConfig;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminEmail;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminReservation;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminReservationRow;
import com.dbmsproject.airline_reservation_system.dto.DtoReservationSummary;
import com.dbmsproject.airline_reservation_system.entities.DeliveryStatus;
import com.dbmsproject.airline_reservation_system.entities.EmailType;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;
import com.dbmsproject.airline_reservation_system.entities.UserAccount;
import com.dbmsproject.airline_reservation_system.repository.IEmailNotificationRepository;
import com.dbmsproject.airline_reservation_system.repository.IReservationRepository;
import com.dbmsproject.airline_reservation_system.service.IAdminReservationService;
import com.dbmsproject.airline_reservation_system.service.IEmailService;
import com.dbmsproject.airline_reservation_system.service.IReservationService;

@Service
public class AdminReservationServiceImpl implements IAdminReservationService {

	private static final int LATEST = 50;

	private final IReservationRepository reservationRepository;
	private final IEmailNotificationRepository emailRepository;
	private final IReservationService reservationService;
	private final IEmailService emailService;
	private final ReservationViewBuilder viewBuilder;
	private final Clock clock;

	@Autowired
	public AdminReservationServiceImpl(IReservationRepository reservationRepository,
			IEmailNotificationRepository emailRepository, IReservationService reservationService,
			IEmailService emailService, ReservationViewBuilder viewBuilder, Clock clock) {
		this.reservationRepository = reservationRepository;
		this.emailRepository = emailRepository;
		this.reservationService = reservationService;
		this.emailService = emailService;
		this.viewBuilder = viewBuilder;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public List<DtoAdminReservationRow> search(String query) {
		List<Reservation> reservations;
		if (query == null || query.isBlank()) {
			reservations = reservationRepository.findLatest(Limit.of(LATEST));
		} else {
			String q = query.trim();
			reservations = reservationRepository.search(q.toUpperCase(Locale.ROOT),
					"%" + q.toLowerCase(Locale.ROOT) + "%");
		}
		if (reservations.isEmpty()) {
			return List.of();
		}

		// The same rows as My Trips, built for all users of the list at once.
		// The users were fetched with the bookings, so they are real entities, not proxies.
		Map<Long, UserAccount> users = new HashMap<>();
		for (Reservation r : reservations) {
			users.put(r.getUser().getUserId(), r.getUser());
		}
		Map<String, List<Flight>> flights = viewBuilder
				.flightsByPnr(reservations.stream().map(Reservation::getPnr).toList());
		Map<String, DtoReservationSummary> rowsByPnr = new HashMap<>();
		for (DtoReservationSummary s : viewBuilder.buildSummaries(users, reservations, flights)) {
			rowsByPnr.put(s.pnr(), s);
		}

		List<DtoAdminReservationRow> result = new ArrayList<>();
		for (Reservation r : reservations) {
			DtoReservationSummary row = rowsByPnr.get(r.getPnr());
			if (row != null) {
				result.add(new DtoAdminReservationRow(row, r.getUser().getEmail()));
			}
		}
		return result;
	}

	@Override
	@Transactional(readOnly = true)
	public DtoAdminReservation get(String pnr) {
		Reservation r = reservationRepository.findWithUser(upper(pnr)).orElseThrow(() -> notFound(pnr));
		return new DtoAdminReservation(viewBuilder.buildDetail(r), r.getUser().getEmail());
	}

	/** Any time before the first flight leaves, with a full refund and an email to the account holder. */
	@Override
	@Transactional
	public DtoAdminReservation cancel(String pnr) {
		Reservation r = reservationRepository.findByPnrForUpdate(upper(pnr)).orElseThrow(() -> notFound(pnr));
		if (r.getStatus() == ReservationStatus.CANCELLED) {
			throw ApiException.conflict("ALREADY_CANCELLED", "Booking " + r.getPnr() + " is already cancelled.");
		}
		List<Flight> flights = viewBuilder.flightsOf(r.getPnr());
		if (!flights.isEmpty() && !flights.get(0).getDepartureTime().isAfter(TimeConfig.now(clock))) {
			throw ApiException.conflict("CANCELLATION_CLOSED", "The first flight of booking " + r.getPnr()
					+ " left on " + Formats.dateTime(flights.get(0).getDepartureTime()) + "; it can no longer be cancelled.");
		}
		reservationService.cancelReservation(r, true);
		emailService.queue(r, EmailType.BOOKING_CANCELLED);
		return new DtoAdminReservation(viewBuilder.buildDetail(r), r.getUser().getEmail());
	}

	@Override
	@Transactional(readOnly = true)
	public List<DtoAdminEmail> emails(DeliveryStatus status) {
		return emailRepository.findForAdmin(status);
	}

	private static ApiException notFound(String pnr) {
		return ApiException.notFound("Booking " + upper(pnr) + " was not found.");
	}

	private static String upper(String s) {
		return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
	}
}
