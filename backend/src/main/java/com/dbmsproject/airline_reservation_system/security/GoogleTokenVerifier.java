package com.dbmsproject.airline_reservation_system.security;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;

/**
 * Checks a Google ID token (from Google Identity Services in the browser): Google's signature,
 * the expiry, the issuer and that it was made for our client ID. Returns the verified email.
 */
@Component
public class GoogleTokenVerifier {

	private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifier.class);

	// Null while no client ID is set: Google sign-in is off
	private final GoogleIdTokenVerifier verifier;

	@Autowired
	public GoogleTokenVerifier(AppProperties props) {
		String clientId = props.google() == null ? null : props.google().clientId();
		if (clientId == null || clientId.isBlank()) {
			this.verifier = null;
		} else {
			// Downloads and caches Google's public keys on first use
			this.verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
					.setAudience(List.of(clientId.trim()))
					.build();
		}
	}

	/** The email of a valid token whose email Google has verified; 401 otherwise. */
	public String verifiedEmail(String idToken) {
		if (verifier == null) {
			throw new ApiException(HttpStatus.CONFLICT, "GOOGLE_NOT_CONFIGURED",
					"Google sign-in is not set up on this server. Sign in with your email and password.");
		}
		GoogleIdToken token;
		try {
			token = verifier.verify(idToken);
		} catch (GeneralSecurityException | IOException | IllegalArgumentException e) {
			log.warn("Google ID token could not be checked: {}", e.getMessage());
			token = null;
		}
		if (token == null) {
			throw ApiException.unauthorized("Google sign-in failed. Please try again.");
		}
		GoogleIdToken.Payload payload = token.getPayload();
		if (payload.getEmail() == null || !Boolean.TRUE.equals(payload.getEmailVerified())) {
			throw ApiException.unauthorized("Your Google account has no verified email.");
		}
		return payload.getEmail();
	}
}
