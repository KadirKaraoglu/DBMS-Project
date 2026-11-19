package com.dbmsproject.airline_reservation_system.controller;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoLoyaltyFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoMe;

public interface ILoyaltyController {

	DtoMe.Loyalty join(Long userId);

	List<DtoLoyaltyFlight> getMilesFlights(Long userId);
}
