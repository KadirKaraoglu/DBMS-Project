package com.dbmsproject.airline_reservation_system.security;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.dbmsproject.airline_reservation_system.common.Formats;
import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.config.AppProperties;

/**
 * Locks an email after too many wrong passwords. Kept in memory on purpose: a restart clears
 * every lock, which is fine for a single local server.
 */
@Service
public class LoginAttemptService {

	private record Attempts(int failures, LocalDateTime lockedUntil) {
	}

	private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
	private final Clock clock;
	private final int maxFailures;
	private final int lockMinutes;

	@Autowired
	public LoginAttemptService(AppProperties props, Clock clock) {
		this.clock = clock;
		this.maxFailures = props.auth().maxFailedLogins();
		this.lockMinutes = props.auth().lockMinutes();
	}

	/** Throws 423 ACCOUNT_LOCKED while the email is locked. */
	public void checkNotLocked(String email) {
		Attempts a = attempts.get(email);
		if (a != null && a.lockedUntil() != null) {
			if (LocalDateTime.now(clock).isBefore(a.lockedUntil())) {
				throw new ApiException(HttpStatus.LOCKED, "ACCOUNT_LOCKED",
						"Too many wrong passwords. Try again after " + Formats.time(a.lockedUntil()) + ".");
			}
			attempts.remove(email);
		}
	}

	public void failed(String email) {
		attempts.compute(email, (k, a) -> {
			int failures = (a == null ? 0 : a.failures()) + 1;
			if (failures >= maxFailures) {
				return new Attempts(0, LocalDateTime.now(clock).plusMinutes(lockMinutes));
			}
			return new Attempts(failures, null);
		});
	}

	public void succeeded(String email) {
		attempts.remove(email);
	}
}
