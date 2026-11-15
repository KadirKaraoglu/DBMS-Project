package com.dbmsproject.airline_reservation_system.service;

import java.util.List;

import com.dbmsproject.airline_reservation_system.entities.Ticket;

/**
 * Loyalty (F11, Backend part 2). The implementation (LoyaltyServiceImpl) is written in F11; part 2
 * adds its other methods here. This one was agreed early because the admin flight status change
 * (F9, Backend part 1) calls it.
 */
public interface ILoyaltyService {

	/**
	 * Gives miles for tickets that have just become BOARDED. Called by the admin status change to
	 * DEPARTED, inside its transaction, once per flight with all its newly boarded tickets.
	 * <p>
	 * For each ticket: miles only when the ticket's passenger is the account holder of the booking
	 * and that account is a loyalty member; adds the route's distance_miles to miles_balance and
	 * raises the tier when a threshold is passed (never lowers it). Other tickets are skipped.
	 */
	void creditMiles(List<Ticket> boardedTickets);
}
