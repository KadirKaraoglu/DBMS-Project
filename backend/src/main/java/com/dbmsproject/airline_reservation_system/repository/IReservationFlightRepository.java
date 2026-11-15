package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationFlight;
import com.dbmsproject.airline_reservation_system.entities.ReservationFlightId;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface IReservationFlightRepository extends JpaRepository<ReservationFlight, ReservationFlightId> {

	// The flights of the given bookings with route and airports, in travel order
	@Query("""
			select rf from ReservationFlight rf
			join fetch rf.flight f join fetch f.route r join fetch r.departureAirport join fetch r.arrivalAirport
			where rf.id.pnr in :pnrs
			order by f.departureTime""")
	List<ReservationFlight> findForReservations(Collection<String> pnrs);

	// Bookings on one flight that are not cancelled yet, locked: the flight cancellation and the
	// delay emails go to these, and a payment cannot slip in between
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select r from ReservationFlight rf join rf.reservation r
			where rf.id.flightId.flightNo = :flightNo and rf.id.flightId.depDate = :depDate and r.status <> :cancelled
			order by r.pnr""")
	List<Reservation> findActiveReservations(String flightNo, LocalDate depDate, ReservationStatus cancelled);
}
