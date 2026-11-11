package com.dbmsproject.airline_reservation_system.security;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.entities.RoleType;
import com.dbmsproject.airline_reservation_system.entities.UserAccount;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** Creates and checks the JWT. The token carries the user id (subject) and the role. */
@Service
public class JwtService {

	private static final Logger log = LoggerFactory.getLogger(JwtService.class);

	private final SecretKey key;
	private final Clock clock;
	private final int tokenHours;

	@Autowired
	public JwtService(AppProperties props, Clock clock) {
		this.clock = clock;
		this.tokenHours = props.auth().tokenHours();
		String secret = props.auth().jwtSecret();
		if (secret == null || secret.isBlank()) {
			// No key configured (for example in Docker): tokens work until the next restart
			log.warn("app.auth.jwt-secret is not set; using a random key for this run");
			this.key = Jwts.SIG.HS256.key().build();
		} else {
			this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
		}
	}

	public record IssuedToken(String token, LocalDateTime expiresAt) {
	}

	public IssuedToken issue(UserAccount user) {
		Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		Instant expires = now.plus(tokenHours, ChronoUnit.HOURS);
		String token = Jwts.builder()
				.subject(String.valueOf(user.getUserId()))
				.claim("role", user.getRole().name())
				.issuedAt(Date.from(now))
				.expiration(Date.from(expires))
				.signWith(key)
				.compact();
		return new IssuedToken(token, LocalDateTime.ofInstant(expires, clock.getZone()));
	}

	public record TokenUser(Long userId, RoleType role) {
	}

	/** Returns null when the token is missing, expired, tampered with or malformed. */
	public TokenUser read(String token) {
		try {
			Claims claims = Jwts.parser()
					.verifyWith(key)
					.clock(() -> Date.from(clock.instant()))
					.build()
					.parseSignedClaims(token)
					.getPayload();
			return new TokenUser(Long.valueOf(claims.getSubject()), RoleType.valueOf(claims.get("role", String.class)));
		} catch (JwtException | IllegalArgumentException ex) {
			return null;
		}
	}
}
