package com.dbmsproject.airline_reservation_system.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.dbmsproject.airline_reservation_system.entities.LoyaltyTier;

/**
 * Every time limit and business number lives here, never in the code.
 * Defaults are in application.properties under {@code app.*}; secrets in application-local.properties.
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String airlineName, Booking booking, Loyalty loyalty, Auth auth, Admin admin, Mail mail,
		Google google) {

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

		/** Extra services discount in percent; 0 for BASIC and for non-members (null). */
		public int discountFor(LoyaltyTier tier) {
			if (tier == null) {
				return 0;
			}
			return switch (tier) {
				case BASIC -> 0;
				case SILVER -> silverDiscount;
				case GOLD -> goldDiscount;
				case PLATINUM -> platinumDiscount;
			};
		}
	}

	/**
	 * @param tokenHours        JWT lifetime
	 * @param maxFailedLogins   wrong passwords before the account is locked
	 * @param lockMinutes       how long the lock lasts
	 * @param jwtSecret         signing key, at least 32 characters; when empty a random key is made at startup
	 */
	public record Auth(int tokenHours, int maxFailedLogins, int lockMinutes, String jwtSecret) {
	}

	/** The admin account created at startup. Nothing is created when the email is empty. */
	public record Admin(String email, String password) {
	}

	/**
	 * @param enabled  false: emails are written to the log instead of being sent
	 * @param from     sender address (the Gmail account)
	 */
	public record Mail(boolean enabled, String from) {
	}

	/**
	 * Sign in with Google. The OAuth client ID from Google Cloud Console (type "Web application",
	 * authorized JavaScript origin http://localhost:5500). Empty: Google sign-in is off.
	 */
	public record Google(String clientId) {
	}
}
