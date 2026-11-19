package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Ticket;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface ITicketRepository extends JpaRepository<Ticket, String> {

	// Seats taken on a flight. Unpaid bookings hold their seats too; only cancelled tickets free them.
	@Query("""
			select t from Ticket t join fetch t.seat
			where t.flight.id.flightNo = :flightNo and t.flight.id.depDate = :depDate and t.status <> :cancelled""")
	List<Ticket> findSeated(String flightNo, LocalDate depDate, TicketStatus cancelled);

	// [flightNo, cabinCode, tickets] for the search result list
	@Query("""
			select t.flight.id.flightNo, s.cabinClass.cabinCode, count(t) from Ticket t join t.seat s
			where t.flight.id.depDate = :depDate and t.flight.id.flightNo in :flightNos and t.status <> :cancelled
			group by t.flight.id.flightNo, s.cabinClass.cabinCode""")
	List<Object[]> countSold(LocalDate depDate, Collection<String> flightNos, TicketStatus cancelled);

	// The schema allows the same passenger twice on one flight (in two bookings); the service does not
	@Query("""
			select count(t) > 0 from Ticket t
			where t.flight.id.flightNo = :flightNo and t.flight.id.depDate = :depDate
			and t.passengerReservation.id.passengerId = :passengerId and t.status <> :cancelled""")
	boolean passengerHasTicket(String flightNo, LocalDate depDate, Long passengerId, TicketStatus cancelled);

	@Query("""
			select t from Ticket t
			join fetch t.flight f
			join fetch t.passengerReservation pr join fetch pr.passenger
			left join fetch t.seat s left join fetch s.cabinClass
			where pr.id.pnr in :pnrs
			order by f.departureTime, t.ticketNo""")
	List<Ticket> findForReservations(Collection<String> pnrs);

	// One ticket of the user's own bookings, locked until the transaction ends
	// (two clicks on Check in cannot both go through). Another user's ticket is simply not found.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select t from Ticket t
			where t.ticketNo = :ticketNo and t.passengerReservation.reservation.user.userId = :userId""")
	Optional<Ticket> findOwnForUpdate(String ticketNo, Long userId);

	// Is this seat held by an active ticket on the flight? Same columns as uk_ticket_seat.
	@Query("""
			select count(t) > 0 from Ticket t
			where t.flight.id.flightNo = :flightNo and t.flight.id.depDate = :depDate
			and t.seat.id.rowNo = :rowNo and t.seat.id.colLetter = :colLetter and t.status <> :cancelled""")
	boolean isSeatTaken(String flightNo, LocalDate depDate, Integer rowNo, String colLetter, TicketStatus cancelled);

	// [flightNo, depDate, cabinCode, tickets] of active tickets for flights between two dates
	@Query("""
			select t.flight.id.flightNo, t.flight.id.depDate, s.cabinClass.cabinCode, count(t) from Ticket t join t.seat s
			where t.flight.id.depDate between :fromDate and :toDate and t.status <> :cancelled
			group by t.flight.id.flightNo, t.flight.id.depDate, s.cabinClass.cabinCode""")
	List<Object[]> countSoldByFlightAndCabin(LocalDate fromDate, LocalDate toDate, TicketStatus cancelled);

	// Passenger list of a flight, by seat
	@Query("""
			select t from Ticket t
			join fetch t.passengerReservation pr join fetch pr.passenger
			join fetch t.seat s join fetch s.cabinClass
			where t.flight.id.flightNo = :flightNo and t.flight.id.depDate = :depDate and t.status <> :cancelled
			order by s.id.rowNo, s.id.colLetter""")
	List<Ticket> findManifest(String flightNo, LocalDate depDate, TicketStatus cancelled);

	@Query("""
			select t from Ticket t join fetch t.passengerReservation pr join fetch pr.reservation
			where t.flight.id.flightNo = :flightNo and t.flight.id.depDate = :depDate and t.status = :status""")
	List<Ticket> findByFlightAndStatus(String flightNo, LocalDate depDate, TicketStatus status);

	// [flightNo, depDate, from, to, distanceMiles] of the account holder's own tickets in their own bookings
	// with this status, newest first (loyalty: the flights that earned miles)
	@Query("""
			select f.id.flightNo, f.id.depDate, r.departureAirport.airportCode, r.arrivalAirport.airportCode, r.distanceMiles
			from Ticket t join t.flight f join f.route r join t.passengerReservation pr
			where pr.reservation.user.userId = :userId and pr.id.passengerId = :passengerId and t.status = :status
			order by f.departureTime desc""")
	List<Object[]> findOwnFlights(Long userId, Long passengerId, TicketStatus status);
}
