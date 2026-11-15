package com.dbmsproject.airline_reservation_system.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.TicketExtraService;
import com.dbmsproject.airline_reservation_system.entities.TicketExtraServiceId;

@Repository
public interface ITicketExtraServiceRepository extends JpaRepository<TicketExtraService, TicketExtraServiceId> {

	@Query("""
			select e from TicketExtraService e join fetch e.extraService es
			where e.ticket.passengerReservation.id.pnr = :pnr
			order by es.serviceCode""")
	List<TicketExtraService> findForReservation(String pnr);

	// An extra service that was ever sold cannot be deleted
	boolean existsByExtraService_ServiceCode(String serviceCode);
}
