package com.dbmsproject.airline_reservation_system.dto;

import java.util.List;

import com.dbmsproject.airline_reservation_system.entities.AircraftType;
import com.dbmsproject.airline_reservation_system.entities.CabinCrew;
import com.dbmsproject.airline_reservation_system.entities.CabinCrewPosition;
import com.dbmsproject.airline_reservation_system.entities.CrewMember;
import com.dbmsproject.airline_reservation_system.entities.Pilot;
import com.dbmsproject.airline_reservation_system.entities.PilotRank;

// GET /admin/crew. Pilot fields are null for cabin crew and the other way round.
public record DtoCrew(Long employeeId, Kind kind, String firstName, String lastName, String licenseNo, PilotRank rank,
		List<String> qualifiedTypes, CabinCrewPosition position) {

	public enum Kind {
		PILOT,
		CABIN_CREW
	}

	public static DtoCrew of(CrewMember m) {
		if (m instanceof Pilot p) {
			List<String> types = p.getQualifications().stream().map(AircraftType::getTypeCode).sorted().toList();
			return new DtoCrew(p.getEmployeeId(), Kind.PILOT, p.getFirstName(), p.getLastName(), p.getLicenseNo(),
					p.getPilotRank(), types, null);
		}
		CabinCrew c = (CabinCrew) m;
		return new DtoCrew(c.getEmployeeId(), Kind.CABIN_CREW, c.getFirstName(), c.getLastName(), null, null, null,
				c.getPosition());
	}
}
