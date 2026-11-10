package com.dbmsproject.airline_reservation_system.entities;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Adds (M:N between ticket and extra_service) with quantity and pricePaid
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "ticket_extra_service")
public class TicketExtraService {

	@EmbeddedId
	private TicketExtraServiceId id;

	@MapsId("ticketNo")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "ticket_no")
	private Ticket ticket;

	@MapsId("serviceCode")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "service_code")
	private ExtraService extraService;

	@Column(name = "quantity")
	private Integer quantity = 1;

	// unit price x quantity, with the loyalty discount already applied
	@Column(name = "price_paid")
	private BigDecimal pricePaid;
}
