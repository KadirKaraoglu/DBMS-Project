package com.dbmsproject.airline_reservation_system.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.dbmsproject.airline_reservation_system.service.IReservationService;

/**
 * Every 30 seconds: unpaid bookings older than the hold time are cancelled and their seats freed.
 * Creating a booking also runs it first, so a seat is never refused because of an old hold.
 */
@Component
public class HoldExpiryJob {

	private final IReservationService reservationService;

	@Autowired
	public HoldExpiryJob(IReservationService reservationService) {
		this.reservationService = reservationService;
	}

	@Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
	public void run() {
		reservationService.expireHolds();
	}
}
