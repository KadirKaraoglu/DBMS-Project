package com.dbmsproject.airline_reservation_system.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.PassengerReservation;
import com.dbmsproject.airline_reservation_system.entities.PassengerReservationId;

@Repository
public interface IPassengerReservationRepository extends JpaRepository<PassengerReservation, PassengerReservationId> {

	@Query("""
			select pr from PassengerReservation pr join fetch pr.passenger p
			where pr.id.pnr in :pnrs
			order by p.passengerId""")
	List<PassengerReservation> findForReservations(Collection<String> pnrs);
}
