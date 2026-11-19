package com.dbmsproject.airline_reservation_system.controller;

import com.dbmsproject.airline_reservation_system.dto.DtoGoogleLoginUI;
import com.dbmsproject.airline_reservation_system.dto.DtoLogin;
import com.dbmsproject.airline_reservation_system.dto.DtoLoginUI;
import com.dbmsproject.airline_reservation_system.dto.DtoRegisterUI;

public interface IAuthController {

	DtoLogin register(DtoRegisterUI request);

	DtoLogin login(DtoLoginUI request);

	DtoLogin loginWithGoogle(DtoGoogleLoginUI request);
}
