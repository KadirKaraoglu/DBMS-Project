package com.dbmsproject.airline_reservation_system.service;

import java.util.List;

import com.dbmsproject.airline_reservation_system.dto.DtoKnownPassenger;
import com.dbmsproject.airline_reservation_system.dto.DtoMe;
import com.dbmsproject.airline_reservation_system.dto.DtoPassenger;
import com.dbmsproject.airline_reservation_system.dto.DtoPassengerUI;
import com.dbmsproject.airline_reservation_system.dto.DtoPasswordUI;

// The signed-in user's own account (/me)
public interface IAccountService {

	DtoMe getMe(Long userId);

	DtoPassenger saveOwnPassenger(Long userId, DtoPassengerUI request);

	void changePassword(Long userId, DtoPasswordUI request);

	List<DtoKnownPassenger> getKnownPassengers(Long userId);
}
