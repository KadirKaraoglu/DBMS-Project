package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Reservation;
import com.dbmsproject.airline_reservation_system.entities.ReservationStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface IReservationRepository extends JpaRepository<Reservation, String> {

	// The user id is in the query, so a customer can never load another user's booking
	Optional<Reservation> findByPnrAndUser_UserId(String pnr, Long userId);

	// Same, but locks the row until the transaction ends (two clicks on Pay cannot both go through)
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r where r.pnr = :pnr and r.user.userId = :userId")
	Optional<Reservation> findForUpdate(String pnr, Long userId);

	List<Reservation> findByUser_UserIdAndStatusIn(Long userId, Collection<ReservationStatus> statuses);

	// Unpaid bookings whose seat hold has run out
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r where r.status = :status and r.createdAt < :createdBefore")
	List<Reservation> findExpired(ReservationStatus status, LocalDateTime createdBefore);
}
