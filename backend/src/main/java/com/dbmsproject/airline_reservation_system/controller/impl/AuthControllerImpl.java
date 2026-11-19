package com.dbmsproject.airline_reservation_system.controller.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.dbmsproject.airline_reservation_system.controller.IAuthController;
import com.dbmsproject.airline_reservation_system.dto.DtoGoogleLoginUI;
import com.dbmsproject.airline_reservation_system.dto.DtoLogin;
import com.dbmsproject.airline_reservation_system.dto.DtoLoginUI;
import com.dbmsproject.airline_reservation_system.dto.DtoRegisterUI;
import com.dbmsproject.airline_reservation_system.service.IAuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthControllerImpl implements IAuthController {

	private final IAuthService authService;

	@Autowired
	public AuthControllerImpl(IAuthService authService) {
		this.authService = authService;
	}

	@Override
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public DtoLogin register(@Valid @RequestBody DtoRegisterUI request) {
		return authService.register(request);
	}

	@Override
	@PostMapping("/login")
	public DtoLogin login(@Valid @RequestBody DtoLoginUI request) {
		return authService.login(request);
	}

	@Override
	@PostMapping("/google")
	public DtoLogin loginWithGoogle(@Valid @RequestBody DtoGoogleLoginUI request) {
		return authService.loginWithGoogle(request);
	}
}
