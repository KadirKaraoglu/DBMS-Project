package com.dbmsproject.airline_reservation_system.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Payment;

@Repository
public interface IPaymentRepository extends JpaRepository<Payment, Long> {

	// Every attempt of the given bookings, oldest first
	@Query("""
			select p from Payment p
			where p.reservation.pnr in :pnrs
			order by p.paidAt, p.paymentId""")
	List<Payment> findForReservations(Collection<String> pnrs);

	// Dashboard revenue from the report view v_daily_revenue (V4): [revenue_date, revenue] since a day
	@Query(value = "select revenue_date, revenue from v_daily_revenue where revenue_date >= :fromDate",
			nativeQuery = true)
	List<Object[]> dailyRevenueSince(LocalDate fromDate);
}
