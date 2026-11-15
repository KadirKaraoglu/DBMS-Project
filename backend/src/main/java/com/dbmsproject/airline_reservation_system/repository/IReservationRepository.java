package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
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

	// Admin: the newest bookings, with their account (the email is shown)
	@Query("select r from Reservation r join fetch r.user order by r.createdAt desc, r.pnr")
	List<Reservation> findLatest(Limit limit);

	// Admin search: the exact PNR, or part of the account email
	@Query("""
			select r from Reservation r join fetch r.user u
			where r.pnr = :pnr or lower(u.email) like :email
			order by r.createdAt desc, r.pnr""")
	List<Reservation> search(String pnr, String email);

	// Admin: any booking by PNR, locked (the admin may cancel it)
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Reservation r join fetch r.user where r.pnr = :pnr")
	Optional<Reservation> findByPnrForUpdate(String pnr);

	@Query("select r from Reservation r join fetch r.user where r.pnr = :pnr")
	Optional<Reservation> findWithUser(String pnr);

	// Dashboard: bookings made since a moment
	List<Reservation> findByCreatedAtGreaterThanEqual(LocalDateTime from);
}
