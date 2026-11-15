package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.FlightId;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;

@Repository
public interface IFlightRepository extends JpaRepository<Flight, FlightId> {

	@Query("""
			select f from Flight f
			join fetch f.route r join fetch r.departureAirport d join fetch r.arrivalAirport a
			join fetch f.aircraft ac join fetch ac.aircraftType
			where d.airportCode = :from and a.airportCode = :to and f.id.depDate = :date
			and f.status in :statuses and f.departureTime >= :earliest
			order by f.departureTime""")
	List<Flight> search(String from, String to, LocalDate date, Collection<FlightStatus> statuses,
			LocalDateTime earliest);

	// One flight with its route, airports and aircraft type
	@Query("""
			select f from Flight f
			join fetch f.route r join fetch r.departureAirport join fetch r.arrivalAirport
			join fetch f.aircraft ac join fetch ac.aircraftType
			where f.id.flightNo = :flightNo and f.id.depDate = :depDate""")
	Optional<Flight> findDetailed(String flightNo, LocalDate depDate);

	// A route or an aircraft with flights cannot be deleted
	boolean existsById_FlightNo(String flightNo);

	boolean existsByAircraft_RegNo(String regNo);
}
