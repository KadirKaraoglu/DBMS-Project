package com.dbmsproject.airline_reservation_system.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Aircraft;

@Repository
public interface IAircraftRepository extends JpaRepository<Aircraft, String> {

	@Query("select a from Aircraft a join fetch a.aircraftType order by a.regNo")
	List<Aircraft> findAllWithType();
}
