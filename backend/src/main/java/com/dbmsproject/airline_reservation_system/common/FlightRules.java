package com.dbmsproject.airline_reservation_system.common;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.entities.AircraftType;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;

/** Small rules several services share. All limits come from AppProperties. */
public final class FlightRules {

	/** Only these flights are sold (decision: SCHEDULED or DELAYED). */
	public static final Set<FlightStatus> ON_SALE = EnumSet.of(FlightStatus.SCHEDULED, FlightStatus.DELAYED);

	private FlightRules() {
	}

	/** On sale and at least salesCloseHours before departure. */
	public static boolean isBookable(Flight flight, LocalDateTime now, AppProperties.Booking booking) {
		return ON_SALE.contains(flight.getStatus())
				&& !flight.getDepartureTime().isBefore(now.plusHours(booking.salesCloseHours()));
	}

	/** "Airbus A320", "Boeing 737-800" */
	public static String modelName(AircraftType type) {
		return type.getManufacturer() + " " + type.getModel();
	}
}
