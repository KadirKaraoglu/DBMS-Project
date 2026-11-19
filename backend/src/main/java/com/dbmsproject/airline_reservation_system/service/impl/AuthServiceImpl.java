package com.dbmsproject.airline_reservation_system.service.impl;

import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.dto.DtoGoogleLoginUI;
import com.dbmsproject.airline_reservation_system.dto.DtoLogin;
import com.dbmsproject.airline_reservation_system.dto.DtoLoginUI;
import com.dbmsproject.airline_reservation_system.dto.DtoRegisterUI;
import com.dbmsproject.airline_reservation_system.entities.RoleType;
import com.dbmsproject.airline_reservation_system.entities.UserAccount;
import com.dbmsproject.airline_reservation_system.repository.IUserAccountRepository;
import com.dbmsproject.airline_reservation_system.security.GoogleTokenVerifier;
import com.dbmsproject.airline_reservation_system.security.JwtService;
import com.dbmsproject.airline_reservation_system.security.LoginAttemptService;
import com.dbmsproject.airline_reservation_system.service.IAuthService;

@Service
public class AuthServiceImpl implements IAuthService {

	private final IUserAccountRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final LoginAttemptService loginAttempts;
	private final GoogleTokenVerifier googleVerifier;

	@Autowired
	public AuthServiceImpl(IUserAccountRepository userRepository, PasswordEncoder passwordEncoder,
			JwtService jwtService, LoginAttemptService loginAttempts, GoogleTokenVerifier googleVerifier) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.loginAttempts = loginAttempts;
		this.googleVerifier = googleVerifier;
	}

	/** Emails are compared without case and spaces: "Alex@Example.com " is the same account. */
	public static String normalizeEmail(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

	@Override
	@Transactional
	public DtoLogin register(DtoRegisterUI request) {
		String email = normalizeEmail(request.email());
		if (userRepository.existsByEmail(email)) {
			throw ApiException.conflict("EMAIL_TAKEN", "An account with this email already exists. Sign in instead.");
		}
		UserAccount user = new UserAccount();
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		user.setRole(RoleType.CUSTOMER);
		userRepository.save(user);
		return toLogin(user);
	}

	@Override
	@Transactional(readOnly = true)
	public DtoLogin login(DtoLoginUI request) {
		String email = normalizeEmail(request.email());
		loginAttempts.checkNotLocked(email);

		Optional<UserAccount> optional = userRepository.findByEmail(email);
		// Same answer for an unknown email and a wrong password: nobody can test which emails exist
		if (optional.isEmpty() || optional.get().getPasswordHash() == null
				|| !passwordEncoder.matches(request.password(), optional.get().getPasswordHash())) {
			loginAttempts.failed(email);
			throw ApiException.unauthorized("Wrong email or password.");
		}
		loginAttempts.succeeded(email);
		return toLogin(optional.get());
	}

	/**
	 * Google has verified the email, so the account with the same email is signed in (also one made
	 * with a password). A new email gets a customer account without a password (password_hash null).
	 */
	@Override
	@Transactional
	public DtoLogin loginWithGoogle(DtoGoogleLoginUI request) {
		String email = normalizeEmail(googleVerifier.verifiedEmail(request.idToken()));
		Optional<UserAccount> optional = userRepository.findByEmail(email);
		if (optional.isPresent()) {
			return toLogin(optional.get());
		}
		UserAccount user = new UserAccount();
		user.setEmail(email);
		user.setRole(RoleType.CUSTOMER);
		userRepository.save(user);
		return toLogin(user);
	}

	private DtoLogin toLogin(UserAccount user) {
		JwtService.IssuedToken token = jwtService.issue(user);
		return new DtoLogin(token.token(), token.expiresAt(),
				new DtoLogin.User(user.getUserId(), user.getEmail(), user.getRole()));
	}
}
