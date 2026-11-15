package com.dbmsproject.airline_reservation_system.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.dto.DtoAdminEmail;
import com.dbmsproject.airline_reservation_system.entities.DeliveryStatus;
import com.dbmsproject.airline_reservation_system.entities.EmailNotification;

@Repository
public interface IEmailNotificationRepository extends JpaRepository<EmailNotification, Long> {

	// Admin email list, newest first; status is optional. n.reservation.pnr reads the foreign key, no join.
	@Query("""
			select new com.dbmsproject.airline_reservation_system.dto.DtoAdminEmail(
				n.notificationId, n.emailType, n.deliveryStatus, n.recipientEmail, n.reservation.pnr, n.sentAt)
			from EmailNotification n
			where (:status is null or n.deliveryStatus = :status)
			order by n.notificationId desc""")
	List<DtoAdminEmail> findForAdmin(DeliveryStatus status);

	long countByDeliveryStatus(DeliveryStatus status);
}
