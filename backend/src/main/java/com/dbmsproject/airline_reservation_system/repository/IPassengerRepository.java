package com.dbmsproject.airline_reservation_system.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Passenger;

@Repository
public interface IPassengerRepository extends JpaRepository<Passenger, Long> {

	// Everyone who was on one of the user's bookings ("previous passengers")
	@Query("""
			select distinct p from PassengerReservation pr join pr.passenger p
			where pr.reservation.user.userId = :userId
			order by p.firstName, p.lastName""")
	List<Passenger> findBookedBy(Long userId);
}
