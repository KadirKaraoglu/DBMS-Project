package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Baggage;

@Repository
public interface IBaggageRepository extends JpaRepository<Baggage, String> {

	@Query("""
			select b from Baggage b
			where b.ticket.passengerReservation.id.pnr = :pnr
			order by b.tagNo""")
	List<Baggage> findForReservation(String pnr);

	// Bags already on a ticket, to check the allowance
	long countByTicket_TicketNo(String ticketNo);

	// The ticket number is in the query, so a bag of another ticket is simply not found
	Optional<Baggage> findByTagNoAndTicket_TicketNo(String tagNo, String ticketNo);

	// [ticketNo, bags] for the passenger list of one flight
	@Query("""
			select b.ticket.ticketNo, count(b) from Baggage b
			where b.ticket.flight.id.flightNo = :flightNo and b.ticket.flight.id.depDate = :depDate
			group by b.ticket.ticketNo""")
	List<Object[]> countByTicketForFlight(String flightNo, LocalDate depDate);
}
