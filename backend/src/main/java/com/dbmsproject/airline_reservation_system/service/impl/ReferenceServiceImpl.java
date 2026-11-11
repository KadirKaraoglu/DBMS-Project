package com.dbmsproject.airline_reservation_system.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.dto.DtoAirport;
import com.dbmsproject.airline_reservation_system.dto.DtoCabinClass;
import com.dbmsproject.airline_reservation_system.dto.DtoExtraService;
import com.dbmsproject.airline_reservation_system.dto.DtoPopularRoute;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.repository.IAirportRepository;
import com.dbmsproject.airline_reservation_system.repository.ICabinClassRepository;
import com.dbmsproject.airline_reservation_system.repository.IExtraServiceRepository;
import com.dbmsproject.airline_reservation_system.repository.IRouteRepository;
import com.dbmsproject.airline_reservation_system.service.IReferenceService;

@Service
@Transactional(readOnly = true)
public class ReferenceServiceImpl implements IReferenceService {

	private final IAirportRepository airportRepository;
	private final ICabinClassRepository cabinClassRepository;
	private final IExtraServiceRepository extraServiceRepository;
	private final IRouteRepository routeRepository;

	@Autowired
	public ReferenceServiceImpl(IAirportRepository airportRepository, ICabinClassRepository cabinClassRepository,
			IExtraServiceRepository extraServiceRepository, IRouteRepository routeRepository) {
		this.airportRepository = airportRepository;
		this.cabinClassRepository = cabinClassRepository;
		this.extraServiceRepository = extraServiceRepository;
		this.routeRepository = routeRepository;
	}

	@Override
	public List<DtoAirport> getAirports() {
		return airportRepository.findAll(Sort.by("city")).stream().map(DtoAirport::of).toList();
	}

	@Override
	public List<DtoCabinClass> getCabinClasses() {
		return cabinClassRepository.findAll(Sort.by("cabinCode")).stream().map(DtoCabinClass::of).toList();
	}

	@Override
	public List<DtoExtraService> getExtraServices() {
		return extraServiceRepository.findAll(Sort.by("serviceCode")).stream().map(DtoExtraService::of).toList();
	}

	@Override
	public List<DtoPopularRoute> getPopularRoutes() {
		return routeRepository.findPopular(TicketStatus.CANCELLED);
	}
}
