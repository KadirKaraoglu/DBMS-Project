package com.dbmsproject.airline_reservation_system.dto;

/**
 * Allowed characters for free-text fields that are shown on other people's screens (the admin sees
 * every passenger). Keeping out characters like < and > stops HTML from being stored as a name.
 */
public final class InputPatterns {

	// Letters of any language, spaces, periods, hyphens and apostrophes (O'Brien, Mary-Jane, Jr.)
	public static final String NAME = "^[\\p{L}\\p{M} .'-]*$";
	public static final String NAME_MESSAGE = "Use letters, spaces, hyphens and apostrophes only.";

	// Digits, spaces and + ( ) - . as in "+1 713-555-0100"
	public static final String PHONE = "^[0-9 +().-]*$";
	public static final String PHONE_MESSAGE = "Use digits, spaces and + ( ) - only.";

	private InputPatterns() {
	}
}
