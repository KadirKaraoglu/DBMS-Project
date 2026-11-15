package com.dbmsproject.airline_reservation_system.service;

import java.time.LocalDate;
import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoCrew;
import com.dbmsproject.airline_reservation_system.dto.DtoCrewAssignmentUI;
import com.dbmsproject.airline_reservation_system.dto.DtoCrewUI;
import com.dbmsproject.airline_reservation_system.entities.DutyRole;

// Admin: pilots and cabin crew, and who flies which flight (F12)
public interface IAdminCrewService {

	List<DtoCrew> list();

	DtoCrew create(DtoCrewUI request);

	DtoCrew update(Long employeeId, DtoCrewUI request);

	void delete(Long employeeId);

	/** Crew who could take the role: right rank or position, qualified on the type, free at that time. */
	List<DtoCrew> available(String flightNo, LocalDate depDate, DutyRole dutyRole);

	DtoAdminFlight assign(String flightNo, LocalDate depDate, DtoCrewAssignmentUI request);

	void unassign(String flightNo, LocalDate depDate, Long employeeId);
}
