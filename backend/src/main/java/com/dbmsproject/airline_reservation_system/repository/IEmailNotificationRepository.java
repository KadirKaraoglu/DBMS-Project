package com.dbmsproject.airline_reservation_system.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.EmailNotification;

@Repository
public interface IEmailNotificationRepository extends JpaRepository<EmailNotification, Long> {
}
