package com.dbmsproject.airline_reservation_system.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.common.error.FieldException;
import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.dto.DtoKnownPassenger;
import com.dbmsproject.airline_reservation_system.dto.DtoMe;
import com.dbmsproject.airline_reservation_system.dto.DtoPassenger;
import com.dbmsproject.airline_reservation_system.dto.DtoPassengerUI;
import com.dbmsproject.airline_reservation_system.dto.DtoPasswordUI;
import com.dbmsproject.airline_reservation_system.entities.LoyaltyAccount;
import com.dbmsproject.airline_reservation_system.entities.Passenger;
import com.dbmsproject.airline_reservation_system.entities.UserAccount;
import com.dbmsproject.airline_reservation_system.repository.IPassengerRepository;
import com.dbmsproject.airline_reservation_system.repository.IUserAccountRepository;
import com.dbmsproject.airline_reservation_system.service.IAccountService;

@Service
public class AccountServiceImpl implements IAccountService {

	private final IUserAccountRepository userRepository;
	private final IPassengerRepository passengerRepository;
	private final PasswordEncoder passwordEncoder;
	private final AppProperties props;

	@Autowired
	public AccountServiceImpl(IUserAccountRepository userRepository, IPassengerRepository passengerRepository,
			PasswordEncoder passwordEncoder, AppProperties props) {
		this.userRepository = userRepository;
		this.passengerRepository = passengerRepository;
		this.passwordEncoder = passwordEncoder;
		this.props = props;
	}

	// The token is valid but the account is gone (database was reset): sign in again
	private UserAccount loadUser(Long userId) {
		Optional<UserAccount> optional = userRepository.findById(userId);
		if (optional.isEmpty()) {
			throw ApiException.unauthorized("Please sign in again.");
		}
		return optional.get();
	}

	@Override
	@Transactional(readOnly = true)
	public DtoMe getMe(Long userId) {
		UserAccount user = loadUser(userId);
		DtoPassenger passenger = user.getPassenger() == null ? null : DtoPassenger.of(user.getPassenger());
		DtoMe.Loyalty loyalty = null;
		// ISA: Hibernate returns a LoyaltyAccount when the user has a loyalty_account row
		if (user instanceof LoyaltyAccount member) {
			loyalty = new DtoMe.Loyalty(member.getMemberNo(), member.getHolderName(), member.getTier(),
					member.getMilesBalance(), props.loyalty().discountFor(member.getTier()));
		}
		boolean hasPassword = user.getPasswordHash() != null;
		return new DtoMe(user.getUserId(), user.getEmail(), user.getRole(), hasPassword, passenger, loyalty);
	}

	@Override
	@Transactional
	public DtoPassenger saveOwnPassenger(Long userId, DtoPassengerUI request) {
		UserAccount user = loadUser(userId);
		Passenger passenger = user.getPassenger();
		if (passenger == null) {
			passenger = new Passenger();
			// The holder's emails go to the account email, which cannot change
			passenger.setEmail(user.getEmail());
		}
		passenger.setFirstName(request.firstName().trim());
		passenger.setLastName(request.lastName().trim());
		passenger.setDateOfBirth(request.dateOfBirth());
		passenger.setPhone(blankToNull(request.phone()));
		passengerRepository.save(passenger);
		user.setPassenger(passenger);
		return DtoPassenger.of(passenger);
	}

	@Override
	@Transactional
	public void changePassword(Long userId, DtoPasswordUI request) {
		UserAccount user = loadUser(userId);
		// Google-only accounts have no password yet and may set one without the current one
		if (user.getPasswordHash() != null && (request.currentPassword() == null
				|| !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash()))) {
			throw new FieldException("currentPassword", "The current password is not correct.");
		}
		user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
	}

	@Override
	@Transactional(readOnly = true)
	public List<DtoKnownPassenger> getKnownPassengers(Long userId) {
		UserAccount user = loadUser(userId);
		List<DtoKnownPassenger> result = new ArrayList<>();
		Long holderId = null;
		if (user.getPassenger() != null) {
			holderId = user.getPassenger().getPassengerId();
			result.add(DtoKnownPassenger.of(user.getPassenger(), true));
		}
		for (Passenger p : passengerRepository.findBookedBy(userId)) {
			if (!p.getPassengerId().equals(holderId)) {
				result.add(DtoKnownPassenger.of(p, false));
			}
		}
		return result;
	}

	static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
