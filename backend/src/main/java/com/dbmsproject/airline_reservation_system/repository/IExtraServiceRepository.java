package com.dbmsproject.airline_reservation_system.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.ExtraService;

@Repository
public interface IExtraServiceRepository extends JpaRepository<ExtraService, String> {
}
