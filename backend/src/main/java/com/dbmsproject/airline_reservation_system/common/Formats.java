package com.dbmsproject.airline_reservation_system.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Text shown to people (error messages, emails): "Mon, Nov 9, 2026", "2:35 PM CT", "SH 101", "$1,234.00". */
public final class Formats {

	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US);
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

	private Formats() {
	}

	public static String date(LocalDate date) {
		return DATE.format(date);
	}

	public static String time(LocalDateTime time) {
		return TIME.format(time) + " CT";
	}

	public static String dateTime(LocalDateTime time) {
		return date(time.toLocalDate()) + ", " + time(time);
	}

	/** SH101 is stored, SH 101 is shown. */
	public static String flightNo(String flightNo) {
		return flightNo.length() > 2 ? flightNo.substring(0, 2) + " " + flightNo.substring(2) : flightNo;
	}

	public static String money(BigDecimal amount) {
		return NumberFormat.getCurrencyInstance(Locale.US).format(amount);
	}

	/** Every amount the API returns has two decimals. */
	public static BigDecimal cents(BigDecimal amount) {
		return amount.setScale(2, RoundingMode.HALF_UP);
	}
}
