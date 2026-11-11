package com.dbmsproject.airline_reservation_system.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.entities.RoleType;
import com.dbmsproject.airline_reservation_system.entities.UserAccount;
import com.dbmsproject.airline_reservation_system.repository.IUserAccountRepository;
import com.dbmsproject.airline_reservation_system.service.impl.AuthServiceImpl;

/**
 * Creates the admin account at startup from app.admin.email and app.admin.password
 * (application-local.properties, or APP_ADMIN_EMAIL / APP_ADMIN_PASSWORD in Docker).
 * Nobody can become admin from the user interface. An existing account is left as it is.
 */
@Component
public class AdminAccountInitializer implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

	private final AppProperties props;
	private final IUserAccountRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	@Autowired
	public AdminAccountInitializer(AppProperties props, IUserAccountRepository userRepository,
			PasswordEncoder passwordEncoder) {
		this.props = props;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		AppProperties.Admin admin = props.admin();
		if (admin == null || admin.email() == null || admin.email().isBlank() || admin.password() == null
				|| admin.password().isBlank()) {
			log.warn("app.admin.email or app.admin.password is not set; no admin account was created");
			return;
		}
		String email = AuthServiceImpl.normalizeEmail(admin.email());
		if (userRepository.existsByEmail(email)) {
			return;
		}
		UserAccount user = new UserAccount();
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(admin.password()));
		user.setRole(RoleType.ADMIN);
		userRepository.save(user);
		log.info("Admin account created: {}", email);
	}
}
