package com.dbmsproject.airline_reservation_system.controller.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IAccountController;
import com.dbmsproject.airline_reservation_system.dto.DtoKnownPassenger;
import com.dbmsproject.airline_reservation_system.dto.DtoMe;
import com.dbmsproject.airline_reservation_system.dto.DtoPassenger;
import com.dbmsproject.airline_reservation_system.dto.DtoPassengerUI;
import com.dbmsproject.airline_reservation_system.dto.DtoPasswordUI;
import com.dbmsproject.airline_reservation_system.service.IAccountService;

import jakarta.validation.Valid;

// userId always comes from the token (JwtAuthFilter), never from the request
@RestController
@RequestMapping("/api/me")
public class AccountControllerImpl implements IAccountController {

	private final IAccountService accountService;

	@Autowired
	public AccountControllerImpl(IAccountService accountService) {
		this.accountService = accountService;
	}

	@Override
	@GetMapping
	public DtoMe getMe(@AuthenticationPrincipal Long userId) {
		return accountService.getMe(userId);
	}

	@Override
	@PutMapping("/passenger")
	public DtoPassenger saveOwnPassenger(@AuthenticationPrincipal Long userId,
			@Valid @RequestBody DtoPassengerUI request) {
		return accountService.saveOwnPassenger(userId, request);
	}

	@Override
	@PutMapping("/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changePassword(@AuthenticationPrincipal Long userId, @Valid @RequestBody DtoPasswordUI request) {
		accountService.changePassword(userId, request);
	}

	@Override
	@GetMapping("/passengers")
	public List<DtoKnownPassenger> getKnownPassengers(@AuthenticationPrincipal Long userId) {
		return accountService.getKnownPassengers(userId);
	}
}
