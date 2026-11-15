package com.dbmsproject.airline_reservation_system.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.CabinCrew;
import com.dbmsproject.airline_reservation_system.entities.CrewMember;
import com.dbmsproject.airline_reservation_system.entities.Pilot;

import jakarta.persistence.LockModeType;

@Repository
public interface ICrewMemberRepository extends JpaRepository<CrewMember, Long> {

	// Pilots with their aircraft types in one query
	@Query("select distinct p from Pilot p left join fetch p.qualifications")
	List<Pilot> findAllPilots();

	@Query("select c from CabinCrew c")
	List<CabinCrew> findAllCabinCrew();

	// The license number is unique (uk_pilot_license); excludeId skips the pilot being edited
	@Query("select count(p) > 0 from Pilot p where p.licenseNo = :licenseNo and p.employeeId <> :excludeId")
	boolean licenseTaken(String licenseNo, Long excludeId);

	// Locks the person while they are assigned: the same person cannot be put on two overlapping
	// flights by two requests at the same moment (each request locks only its own flight)
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select m from CrewMember m where m.employeeId = :employeeId")
	Optional<CrewMember> findForUpdate(Long employeeId);
}
