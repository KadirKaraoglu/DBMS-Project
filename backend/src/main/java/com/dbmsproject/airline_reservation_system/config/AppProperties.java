package com.dbmsproject.airline_reservation_system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Every time limit and business number lives here, never in the code.
 * Defaults are in application.properties under {@code app.*}.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Booking booking, Loyalty loyalty, Auth auth) {

	/**
	 * @param holdMinutes          how long an unpaid booking holds its seats
	 * @param salesCloseHours      a flight is no longer sold this close to departure
	 * @param cancelCutoffHours    customers can cancel until this long before the first flight
	 * @param checkInOpensHours    check-in opens this long before departure
	 * @param checkInClosesHours   check-in closes this long before departure
	 * @param returnMinGapHours    the return must leave at least this long after the outbound lands
	 * @param maxPassengers        passengers per booking
	 * @param freeBags             free checked bags per ticket
	 * @param maxBagKg             weight limit per bag
	 */
	public record Booking(int holdMinutes, int salesCloseHours, int cancelCutoffHours, int checkInOpensHours,
			int checkInClosesHours, int returnMinGapHours, int maxPassengers, int freeBags, double maxBagKg) {
	}

	/** Tier thresholds in miles and the extra services discount of each tier, in percent. */
	public record Loyalty(int silverMiles, int goldMiles, int platinumMiles, int silverDiscount, int goldDiscount,
			int platinumDiscount) {
	}

	/**
	 * @param tokenHours        JWT lifetime
	 * @param maxFailedLogins   wrong passwords before the account is locked
	 * @param lockMinutes       how long the lock lasts
	 */
	public record Auth(int tokenHours, int maxFailedLogins, int lockMinutes) {
	}
}
