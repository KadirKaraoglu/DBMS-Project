package com.dbmsproject.airline_reservation_system.dto;

import jakarta.validation.constraints.NotBlank;

// POST /auth/google: the ID token Google Identity Services gave the page
public record DtoGoogleLoginUI(@NotBlank(message = "The Google token is missing.") String idToken) {
}
