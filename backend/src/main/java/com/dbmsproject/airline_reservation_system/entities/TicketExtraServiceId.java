package com.dbmsproject.airline_reservation_system.entities;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Composite key of ticket_extra_service: (ticket_no, service_code)
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class TicketExtraServiceId implements Serializable {

	@Column(name = "ticket_no")
	private String ticketNo;

	@Column(name = "service_code")
	private String serviceCode;
}
