package com.dbmsproject.airline_reservation_system.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.Seat;
import com.dbmsproject.airline_reservation_system.entities.SeatId;

@Repository
public interface ISeatRepository extends JpaRepository<Seat, SeatId> {

	@Query("""
			select s from Seat s join fetch s.cabinClass
			where s.id.typeCode = :typeCode
			order by s.id.rowNo, s.id.colLetter""")
	List<Seat> findSeatMap(String typeCode);

	// [typeCode, cabinCode, seat count] for every aircraft type
	@Query("""
			select s.id.typeCode, s.cabinClass.cabinCode, count(s) from Seat s
			group by s.id.typeCode, s.cabinClass.cabinCode""")
	List<Object[]> countByTypeAndCabin();
}
