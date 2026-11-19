package com.dbmsproject.airline_reservation_system.service;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoLoyaltyFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoMe;
import com.dbmsproject.airline_reservation_system.entities.Ticket;

/** Loyalty program (F11): joining, the flights that earned miles, and crediting miles. */
public interface ILoyaltyService {

	/** POST /me/loyalty. Needs the passenger details (the card is in that name); starts at BASIC with 0 miles. */
	DtoMe.Loyalty join(Long userId);

	/** GET /me/loyalty/flights: the member's own boarded tickets, newest first. Empty for non-members. */
	List<DtoLoyaltyFlight> getMilesFlights(Long userId);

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
