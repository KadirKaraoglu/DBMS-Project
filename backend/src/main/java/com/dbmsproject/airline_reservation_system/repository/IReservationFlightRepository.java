package com.dbmsproject.airline_reservation_system.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.ReservationFlight;
import com.dbmsproject.airline_reservation_system.entities.ReservationFlightId;

@Repository
public interface IReservationFlightRepository extends JpaRepository<ReservationFlight, ReservationFlightId> {

	// The flights of the given bookings with route and airports, in travel order
	@Query("""
			select rf from ReservationFlight rf
			join fetch rf.flight f join fetch f.route r join fetch r.departureAirport join fetch r.arrivalAirport
			where rf.id.pnr in :pnrs
			order by f.departureTime""")
	List<ReservationFlight> findForReservations(Collection<String> pnrs);
}
