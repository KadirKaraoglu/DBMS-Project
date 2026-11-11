package com.dbmsproject.airline_reservation_system.repository;

import java.util.List;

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
}
