package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.FlightCrewAssignment;
import com.dbmsproject.airline_reservation_system.entities.FlightCrewAssignmentId;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;

@Repository
public interface IFlightCrewAssignmentRepository extends JpaRepository<FlightCrewAssignment, FlightCrewAssignmentId> {

	// The crew of one flight, captain first
	@Query("""
			select a from FlightCrewAssignment a join fetch a.crewMember c
			where a.id.flightId.flightNo = :flightNo and a.id.flightId.depDate = :depDate
			order by a.dutyRole, c.lastName, c.firstName""")
	List<FlightCrewAssignment> findForFlight(String flightNo, LocalDate depDate);

	// Is anyone of this flight's crew on another flight between dep and arr? Used when the flight's
	// times change (delay, edit). Cancelled flights do not count.
	@Query("""
			select count(other) > 0 from FlightCrewAssignment mine, FlightCrewAssignment other
			join other.flight f
			where mine.id.flightId.flightNo = :flightNo and mine.id.flightId.depDate = :depDate
			and other.id.employeeId = mine.id.employeeId
			and not (other.id.flightId.flightNo = :flightNo and other.id.flightId.depDate = :depDate)
			and f.status <> :cancelled and f.departureTime < :arr and :dep < f.arrivalTime""")
	boolean crewBusy(String flightNo, LocalDate depDate, LocalDateTime dep, LocalDateTime arr, FlightStatus cancelled);

	// Everyone who is on some flight between dep and arr (this flight's own crew included).
	// Cancelled flights do not count.
	@Query("""
			select distinct a.id.employeeId from FlightCrewAssignment a join a.flight f
			where f.status <> :cancelled and f.departureTime < :arr and :dep < f.arrivalTime""")
	List<Long> findBusyEmployees(LocalDateTime dep, LocalDateTime arr, FlightStatus cancelled);

	// One person's assignments on flights in the given statuses, with the flight and its aircraft type
	@Query("""
			select a from FlightCrewAssignment a
			join fetch a.flight f join fetch f.aircraft ac join fetch ac.aircraftType
			where a.id.employeeId = :employeeId and f.status in :statuses
			order by f.departureTime""")
	List<FlightCrewAssignment> findForEmployee(Long employeeId, Collection<FlightStatus> statuses);
}
