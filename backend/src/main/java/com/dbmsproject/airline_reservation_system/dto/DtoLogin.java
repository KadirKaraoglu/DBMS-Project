package com.dbmsproject.airline_reservation_system.dto;

import java.time.LocalDateTime;

import com.dbmsproject.airline_reservation_system.entities.RoleType;

// Answer of sign-up and login
public record DtoLogin(String token, LocalDateTime expiresAt, User user) {

	public record User(Long userId, String email, RoleType role) {
	}
}
