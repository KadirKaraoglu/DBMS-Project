package com.dbmsproject.airline_reservation_system.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.dto.DtoPopularRoute;
import com.dbmsproject.airline_reservation_system.entities.Route;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;

@Repository
public interface IRouteRepository extends JpaRepository<Route, String> {

	// Airport pairs ordered by tickets sold. A pair has several flight numbers (morning and evening),
	// so it is grouped by airports, not by flight_no. The left join keeps pairs without sales (count 0).
	@Query("""
			select new com.dbmsproject.airline_reservation_system.dto.DtoPopularRoute(
				d.airportCode, d.city, a.airportCode, a.city, count(t))
			from Route r join r.departureAirport d join r.arrivalAirport a
			left join Ticket t on t.flight.id.flightNo = r.flightNo and t.status <> :cancelled
			group by d.airportCode, d.city, a.airportCode, a.city
			order by count(t) desc, min(r.flightNo)
			limit 4""")
	List<DtoPopularRoute> findPopular(TicketStatus cancelled);

	@Query("select r from Route r join fetch r.departureAirport join fetch r.arrivalAirport order by r.flightNo")
	List<Route> findAllWithAirports();

	// Is the airport the start or the end of any route? (it cannot be deleted then)
	@Query("select count(r) > 0 from Route r where r.departureAirport.airportCode = :code or r.arrivalAirport.airportCode = :code")
	boolean usesAirport(String code);
}
