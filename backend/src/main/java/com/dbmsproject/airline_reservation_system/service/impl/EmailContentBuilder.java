package com.dbmsproject.airline_reservation_system.service.impl;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.dto.DtoPayment;
import com.dbmsproject.airline_reservation_system.dto.DtoReservation;
import com.dbmsproject.airline_reservation_system.entities.EmailType;
import com.dbmsproject.airline_reservation_system.entities.PaymentStatus;
import com.dbmsproject.airline_reservation_system.entities.Reservation;

/** Subject and simple HTML of the four booking emails. No attachments. */
@Component
public class EmailContentBuilder {

	public record Content(String subject, String html) {
	}

	private final ReservationViewBuilder viewBuilder;
	private final AppProperties props;

	@Autowired
	public EmailContentBuilder(ReservationViewBuilder viewBuilder, AppProperties props) {
		this.viewBuilder = viewBuilder;
		this.props = props;
	}

	public Content build(EmailType type, Reservation reservation) {
		DtoReservation r = viewBuilder.buildDetail(reservation);
		String airline = props.airlineName();
		BigDecimal refunded = BigDecimal.ZERO;
		for (DtoPayment p : r.payments()) {
			if (p.status() == PaymentStatus.REFUNDED) {
				refunded = refunded.add(p.amount());
			}
		}

		String subject;
		String intro;
		switch (type) {
			case BOOKING_CONFIRMED -> {
				subject = "Your booking " + r.pnr() + " is confirmed";
				intro = "Thank you for flying with " + airline + ". Your payment of " + Formats.money(r.totals().total())
						+ " was received and your booking is confirmed.";
			}
			case BOOKING_CANCELLED -> {
				subject = "Your booking " + r.pnr() + " was cancelled";
				intro = "Your booking has been cancelled."
						+ (refunded.signum() > 0 ? " A full refund of " + Formats.money(refunded) + " is on its way." : "");
			}
			case FLIGHT_DELAYED -> {
				subject = "Flight delay on booking " + r.pnr();
				intro = "One of your flights is delayed. The new times are below.";
			}
			case FLIGHT_CANCELLED -> {
				subject = "Your flight was cancelled (booking " + r.pnr() + ")";
				intro = "We are sorry: " + airline + " had to cancel a flight in your booking. The whole booking is cancelled"
						+ (refunded.signum() > 0 ? " and " + Formats.money(refunded) + " is refunded in full." : ".");
			}
			default -> throw new IllegalArgumentException("Unknown email type " + type);
		}

		StringBuilder html = new StringBuilder();
		html.append("<div style=\"font-family:Arial,sans-serif;color:#333;max-width:600px\">");
		html.append("<h2 style=\"color:#F47B20;margin-bottom:4px\">").append(esc(airline)).append("</h2>");
		html.append("<p>").append(esc(intro)).append("</p>");
		html.append("<p><b>Booking reference:</b> ").append(r.pnr()).append("</p>");

		html.append("<table cellpadding=\"6\" style=\"border-collapse:collapse;width:100%\">");
		html.append("<tr style=\"background:#f3f3f3;text-align:left\"><th>Flight</th><th>Route</th><th>Departs</th>"
				+ "<th>Arrives</th><th>Status</th></tr>");
		for (DtoReservation.Flight f : r.flights()) {
			html.append("<tr><td>").append(Formats.flightNo(f.flightNo())).append("</td><td>").append(f.from())
					.append(" &rarr; ").append(f.to()).append("</td><td>").append(Formats.dateTime(f.departureTime()))
					.append("</td><td>").append(Formats.time(f.arrivalTime())).append("</td><td>").append(f.status())
					.append("</td></tr>");
		}
		html.append("</table>");

		// Seat of each passenger on each flight
		Map<String, String> flightNames = new HashMap<>();
		for (DtoReservation.Flight f : r.flights()) {
			flightNames.put(f.flightNo() + f.depDate(), Formats.flightNo(f.flightNo()));
		}
		html.append("<p><b>Passengers</b></p><ul>");
		for (DtoReservation.Passenger p : r.passengers()) {
			html.append("<li>").append(esc(p.firstName() + " " + p.lastName()));
			for (DtoReservation.Ticket t : p.tickets()) {
				if (t.seat() != null) {
					html.append(" &middot; ").append(flightNames.get(t.flightNo() + t.depDate())).append(" seat ")
							.append(t.seat().row()).append(t.seat().letter());
				}
			}
			html.append("</li>");
		}
		html.append("</ul>");
		html.append("<p><b>Total:</b> ").append(Formats.money(r.totals().total())).append("</p>");
		html.append("<p style=\"color:#777;font-size:12px\">All times are Central Time (CT). "
				+ "This is a student project; no real flight was booked.</p>");
		html.append("</div>");
		return new Content(subject + " - " + airline, html.toString());
	}

	// Names are typed by users, so they are escaped before going into HTML
	private static String esc(String text) {
		return HtmlUtils.htmlEscape(text);
	}
}
