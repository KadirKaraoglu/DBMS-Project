package com.dbmsproject.airline_reservation_system.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.FlightRules;
import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.common.error.FieldException;
import com.dbmsproject.airline_reservation_system.dto.DtoAdminFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoCrew;
import com.dbmsproject.airline_reservation_system.dto.DtoCrewAssignmentUI;
import com.dbmsproject.airline_reservation_system.dto.DtoCrewUI;
import com.dbmsproject.airline_reservation_system.entities.AircraftType;
import com.dbmsproject.airline_reservation_system.entities.CabinCrew;
import com.dbmsproject.airline_reservation_system.entities.CabinCrewPosition;
import com.dbmsproject.airline_reservation_system.entities.CrewMember;
import com.dbmsproject.airline_reservation_system.entities.DutyRole;
import com.dbmsproject.airline_reservation_system.entities.Flight;
import com.dbmsproject.airline_reservation_system.entities.FlightCrewAssignment;
import com.dbmsproject.airline_reservation_system.entities.FlightCrewAssignmentId;
import com.dbmsproject.airline_reservation_system.entities.FlightStatus;
import com.dbmsproject.airline_reservation_system.entities.Pilot;
import com.dbmsproject.airline_reservation_system.repository.IAircraftTypeRepository;
import com.dbmsproject.airline_reservation_system.repository.ICrewMemberRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightCrewAssignmentRepository;
import com.dbmsproject.airline_reservation_system.repository.IFlightRepository;
import com.dbmsproject.airline_reservation_system.service.IAdminCrewService;
import com.dbmsproject.airline_reservation_system.service.IAdminFlightService;

import jakarta.persistence.EntityManager;

/**
 * Crew records and assignments. A pilot flies as their rank (CAPTAIN or FIRST_OFFICER) and only on
 * the aircraft types they are qualified for; cabin crew fly as their position. Nobody is on two
 * overlapping flights. A flight has at most one captain and one first officer, and any number of
 * cabin crew. The crew of a flight changes only until boarding starts.
 */
@Service
public class AdminCrewServiceImpl implements IAdminCrewService {

	/** Crew changes stop when boarding starts. */
	private static final Set<FlightStatus> CREW_EDITABLE = EnumSet.of(FlightStatus.SCHEDULED, FlightStatus.DELAYED);

	/** Flights that have not landed: their crew must stay valid when a person's record changes. */
	private static final Set<FlightStatus> NOT_FLOWN = EnumSet.of(FlightStatus.SCHEDULED, FlightStatus.DELAYED,
			FlightStatus.BOARDING, FlightStatus.DEPARTED);

	/** Only one person per flight in these roles. */
	private static final Set<DutyRole> SINGLE_ROLES = EnumSet.of(DutyRole.CAPTAIN, DutyRole.FIRST_OFFICER);

	private final ICrewMemberRepository crewRepository;
	private final IFlightCrewAssignmentRepository assignmentRepository;
	private final IFlightRepository flightRepository;
	private final IAircraftTypeRepository aircraftTypeRepository;
	private final IAdminFlightService flightService;
	private final EntityManager entityManager;

	@Autowired
	public AdminCrewServiceImpl(ICrewMemberRepository crewRepository,
			IFlightCrewAssignmentRepository assignmentRepository, IFlightRepository flightRepository,
			IAircraftTypeRepository aircraftTypeRepository, IAdminFlightService flightService,
			EntityManager entityManager) {
		this.crewRepository = crewRepository;
		this.assignmentRepository = assignmentRepository;
		this.flightRepository = flightRepository;
		this.aircraftTypeRepository = aircraftTypeRepository;
		this.flightService = flightService;
		this.entityManager = entityManager;
	}

	// ------------------------------------------------------------------
	// Crew records
	// ------------------------------------------------------------------

	@Override
	@Transactional(readOnly = true)
	public List<DtoCrew> list() {
		List<CrewMember> all = new ArrayList<>();
		all.addAll(crewRepository.findAllPilots());
		all.addAll(crewRepository.findAllCabinCrew());
		return all.stream().sorted(BY_NAME).map(DtoCrew::of).toList();
	}

	@Override
	@Transactional
	public DtoCrew create(DtoCrewUI request) {
		CrewMember m;
		if (request.kind() == DtoCrew.Kind.PILOT) {
			Pilot p = new Pilot();
			fillPilot(p, request, 0L);
			m = p;
		} else {
			CabinCrew c = new CabinCrew();
			c.setPosition(position(request));
			m = c;
		}
		m.setFirstName(request.firstName().trim());
		m.setLastName(request.lastName().trim());
		// employee_id is generated by the database (IDENTITY)
		entityManager.persist(m);
		return DtoCrew.of(m);
	}

	@Override
	@Transactional
	public DtoCrew update(Long employeeId, DtoCrewUI request) {
		CrewMember m = load(employeeId);
		DtoCrew.Kind kind = m instanceof Pilot ? DtoCrew.Kind.PILOT : DtoCrew.Kind.CABIN_CREW;
		if (request.kind() != kind) {
			throw new FieldException("kind", "A pilot cannot become cabin crew or the other way round. Add a new crew member instead.");
		}
		m.setFirstName(request.firstName().trim());
		m.setLastName(request.lastName().trim());

		// The person's flights that have not landed must still fit the new rank, position or types
		List<FlightCrewAssignment> upcoming = assignmentRepository.findForEmployee(employeeId, NOT_FLOWN);
		if (m instanceof Pilot p) {
			fillPilot(p, request, employeeId);
			DutyRole role = roleOf(p);
			for (FlightCrewAssignment a : upcoming) {
				AircraftType type = a.getFlight().getAircraft().getAircraftType();
				if (a.getDutyRole() != role || !p.getQualifications().contains(type)) {
					throw stillAssigned(m, a);
				}
			}
		} else {
			CabinCrew c = (CabinCrew) m;
			c.setPosition(position(request));
			for (FlightCrewAssignment a : upcoming) {
				if (a.getDutyRole() != roleOf(c)) {
					throw stillAssigned(m, a);
				}
			}
		}
		return DtoCrew.of(m);
	}

	@Override
	@Transactional
	public void delete(Long employeeId) {
		CrewMember m = load(employeeId);
		List<FlightCrewAssignment> upcoming = assignmentRepository.findForEmployee(employeeId, NOT_FLOWN);
		if (!upcoming.isEmpty()) {
			throw stillAssigned(m, upcoming.get(0));
		}
		// Assignments on landed or cancelled flights go with the person (fk_assign_crew ON DELETE CASCADE)
		crewRepository.delete(m);
	}

	private void fillPilot(Pilot p, DtoCrewUI request, Long excludeId) {
		String license = request.licenseNo() == null ? "" : request.licenseNo().trim().toUpperCase(Locale.ROOT);
		if (license.isEmpty()) {
			throw new FieldException("licenseNo", "Enter the license number.");
		}
		if (crewRepository.licenseTaken(license, excludeId)) {
			throw ApiException.conflict("ALREADY_EXISTS", "Another pilot has license " + license + ".");
		}
		if (request.rank() == null) {
			throw new FieldException("rank", "Choose captain or first officer.");
		}
		if (request.qualifiedTypes() == null || request.qualifiedTypes().isEmpty()) {
			throw new FieldException("qualifiedTypes", "Choose at least one aircraft type.");
		}
		Set<AircraftType> types = new HashSet<>();
		for (String code : request.qualifiedTypes()) {
			String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
			types.add(aircraftTypeRepository.findById(c)
					.orElseThrow(() -> new FieldException("qualifiedTypes", "There is no aircraft type " + c + ".")));
		}
		p.setLicenseNo(license);
		p.setPilotRank(request.rank());
		// The collection is changed in place, so Hibernate updates only the rows of pilot_qualification that change
		p.getQualifications().retainAll(types);
		p.getQualifications().addAll(types);
	}

	private static CabinCrewPosition position(DtoCrewUI request) {
		if (request.position() == null) {
			throw new FieldException("position", "Choose purser or flight attendant.");
		}
		return request.position();
	}

	// ------------------------------------------------------------------
	// Assignments
	// ------------------------------------------------------------------

	@Override
	@Transactional(readOnly = true)
	public List<DtoCrew> available(String flightNo, LocalDate depDate, DutyRole dutyRole) {
		Flight f = flightRepository.findDetailed(upper(flightNo), depDate).orElseThrow(() -> flightNotFound(flightNo, depDate));
		AircraftType type = f.getAircraft().getAircraftType();
		// Busy: on any flight at the same time, this flight's own crew included
		Set<Long> busy = new HashSet<>(
				assignmentRepository.findBusyEmployees(f.getDepartureTime(), f.getArrivalTime(), FlightStatus.CANCELLED));

		List<CrewMember> candidates = new ArrayList<>();
		if (dutyRole == DutyRole.CAPTAIN || dutyRole == DutyRole.FIRST_OFFICER) {
			for (Pilot p : crewRepository.findAllPilots()) {
				if (roleOf(p) == dutyRole && p.getQualifications().contains(type)) {
					candidates.add(p);
				}
			}
		} else {
			for (CabinCrew c : crewRepository.findAllCabinCrew()) {
				if (roleOf(c) == dutyRole) {
					candidates.add(c);
				}
			}
		}
		return candidates.stream().filter(m -> !busy.contains(m.getEmployeeId())).sorted(BY_NAME).map(DtoCrew::of)
				.toList();
	}

	@Override
	@Transactional
	public DtoAdminFlight assign(String flightNo, LocalDate depDate, DtoCrewAssignmentUI request) {
		// Locking the flight keeps two requests from both taking its only captain place
		Flight f = editableFlight(flightNo, depDate);
		CrewMember m = crewRepository.findForUpdate(request.employeeId())
				.orElseThrow(() -> ApiException.notFound("Crew member " + request.employeeId() + " was not found."));
		DutyRole role = request.dutyRole();
		String name = fullName(m);

		if (roleOf(m) != role) {
			throw ApiException.conflict("ROLE_MISMATCH", name + " is " + article(roleOf(m)) + " and cannot fly as "
					+ roleName(role) + ".");
		}
		AircraftType type = f.getAircraft().getAircraftType();
		if (m instanceof Pilot p && !p.getQualifications().contains(type)) {
			throw ApiException.conflict("NOT_QUALIFIED", name + " is not qualified to fly the " + FlightRules.modelName(type) + ".");
		}
		for (FlightCrewAssignment a : assignmentRepository.findForFlight(f.getId().getFlightNo(), depDate)) {
			if (a.getCrewMember().getEmployeeId().equals(m.getEmployeeId())) {
				throw ApiException.conflict("ALREADY_ASSIGNED", name + " is already on " + flightName(f) + ".");
			}
			if (a.getDutyRole() == role && SINGLE_ROLES.contains(role)) {
				throw ApiException.conflict("ROLE_TAKEN", flightName(f) + " already has " + article(role) + ": "
						+ fullName(a.getCrewMember()) + ". Remove them first.");
			}
		}
		if (assignmentRepository.findBusyEmployees(f.getDepartureTime(), f.getArrivalTime(), FlightStatus.CANCELLED)
				.contains(m.getEmployeeId())) {
			throw ApiException.conflict("CREW_BUSY", name + " is on another flight at that time.");
		}

		FlightCrewAssignment a = new FlightCrewAssignment();
		a.setId(new FlightCrewAssignmentId(f.getId(), m.getEmployeeId()));
		a.setFlight(f);
		a.setCrewMember(m);
		a.setDutyRole(role);
		entityManager.persist(a);
		return flightService.get(f.getId().getFlightNo(), depDate);
	}

	@Override
	@Transactional
	public void unassign(String flightNo, LocalDate depDate, Long employeeId) {
		Flight f = editableFlight(flightNo, depDate);
		FlightCrewAssignment a = assignmentRepository.findById(new FlightCrewAssignmentId(f.getId(), employeeId))
				.orElseThrow(() -> ApiException.notFound("Crew member " + employeeId + " is not on " + flightName(f) + "."));
		assignmentRepository.delete(a);
	}

	private Flight editableFlight(String flightNo, LocalDate depDate) {
		Flight f = flightRepository.findForUpdate(upper(flightNo), depDate)
				.orElseThrow(() -> flightNotFound(flightNo, depDate));
		if (!CREW_EDITABLE.contains(f.getStatus())) {
			throw ApiException.conflict("FLIGHT_NOT_EDITABLE", "The crew of " + flightName(f)
					+ " can no longer change: the flight is " + f.getStatus() + ".");
		}
		return f;
	}

	// ------------------------------------------------------------------

	private static final Comparator<CrewMember> BY_NAME = Comparator.comparing(CrewMember::getLastName)
			.thenComparing(CrewMember::getFirstName).thenComparing(CrewMember::getEmployeeId);

	/** The duty role a person flies: a pilot's rank or a cabin crew member's position (same names). */
	private static DutyRole roleOf(CrewMember m) {
		if (m instanceof Pilot p) {
			return DutyRole.valueOf(p.getPilotRank().name());
		}
		return DutyRole.valueOf(((CabinCrew) m).getPosition().name());
	}

	private CrewMember load(Long employeeId) {
		return crewRepository.findById(employeeId)
				.orElseThrow(() -> ApiException.notFound("Crew member " + employeeId + " was not found."));
	}

	private static ApiException stillAssigned(CrewMember m, FlightCrewAssignment a) {
		return ApiException.conflict("IN_USE", fullName(m) + " flies " + flightName(a.getFlight()) + " as "
				+ roleName(a.getDutyRole()) + ". Remove that assignment first.");
	}

	private static String fullName(CrewMember m) {
		return m.getFirstName() + " " + m.getLastName();
	}

	private static String flightName(Flight f) {
		return Formats.flightNo(f.getId().getFlightNo()) + " on " + Formats.date(f.getId().getDepDate());
	}

	private static String roleName(DutyRole role) {
		return role.name().toLowerCase(Locale.ROOT).replace('_', ' ');
	}

	private static String article(DutyRole role) {
		return "a " + roleName(role);
	}

	private static ApiException flightNotFound(String flightNo, LocalDate depDate) {
		return ApiException.notFound("Flight " + Formats.flightNo(upper(flightNo)) + " on " + Formats.date(depDate)
				+ " was not found.");
	}

	private static String upper(String s) {
		return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
	}
}
