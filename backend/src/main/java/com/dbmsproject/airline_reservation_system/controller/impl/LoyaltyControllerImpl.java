package com.dbmsproject.airline_reservation_system.controller.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.ILoyaltyController;
import com.dbmsproject.airline_reservation_system.dto.DtoLoyaltyFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoMe;
import com.dbmsproject.airline_reservation_system.service.ILoyaltyService;

// The signed-in user's loyalty membership; userId comes from the token
@RestController
@RequestMapping("/api/me/loyalty")
public class LoyaltyControllerImpl implements ILoyaltyController {

	private final ILoyaltyService loyaltyService;

	@Autowired
	public LoyaltyControllerImpl(ILoyaltyService loyaltyService) {
		this.loyaltyService = loyaltyService;
	}

	@Override
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public DtoMe.Loyalty join(@AuthenticationPrincipal Long userId) {
		return loyaltyService.join(userId);
	}

	@Override
	@GetMapping("/flights")
	public List<DtoLoyaltyFlight> getMilesFlights(@AuthenticationPrincipal Long userId) {
		return loyaltyService.getMilesFlights(userId);
	}
}
