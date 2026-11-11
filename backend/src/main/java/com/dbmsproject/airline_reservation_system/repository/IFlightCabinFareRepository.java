package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.FlightCabinFare;
import com.dbmsproject.airline_reservation_system.entities.FlightCabinFareId;

@Repository
public interface IFlightCabinFareRepository extends JpaRepository<FlightCabinFare, FlightCabinFareId> {

	@Query("""
			select f from FlightCabinFare f join fetch f.cabinClass
			where f.id.flightId.depDate = :depDate and f.id.flightId.flightNo in :flightNos
			order by f.fare""")
	List<FlightCabinFare> findForFlights(LocalDate depDate, Collection<String> flightNos);
}
