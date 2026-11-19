package com.dbmsproject.airline_reservation_system.service.impl;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dbmsproject.airline_reservation_system.common.error.ApiException;
import com.dbmsproject.airline_reservation_system.config.AppProperties;
import com.dbmsproject.airline_reservation_system.dto.DtoLoyaltyFlight;
import com.dbmsproject.airline_reservation_system.dto.DtoMe;
import com.dbmsproject.airline_reservation_system.entities.LoyaltyAccount;
import com.dbmsproject.airline_reservation_system.entities.LoyaltyTier;
import com.dbmsproject.airline_reservation_system.entities.Passenger;
import com.dbmsproject.airline_reservation_system.entities.Ticket;
import com.dbmsproject.airline_reservation_system.entities.TicketStatus;
import com.dbmsproject.airline_reservation_system.entities.UserAccount;
import com.dbmsproject.airline_reservation_system.repository.ILoyaltyAccountRepository;
import com.dbmsproject.airline_reservation_system.repository.ITicketRepository;
import com.dbmsproject.airline_reservation_system.repository.IUserAccountRepository;
import com.dbmsproject.airline_reservation_system.service.ILoyaltyService;

import jakarta.persistence.EntityManager;

@Service
public class LoyaltyServiceImpl implements ILoyaltyService {

	private final IUserAccountRepository userRepository;
	private final ILoyaltyAccountRepository loyaltyRepository;
	private final ITicketRepository ticketRepository;
	private final EntityManager entityManager;
	private final AppProperties props;
	private final SecureRandom random = new SecureRandom();

	@Autowired
	public LoyaltyServiceImpl(IUserAccountRepository userRepository, ILoyaltyAccountRepository loyaltyRepository,
			ITicketRepository ticketRepository, EntityManager entityManager, AppProperties props) {
		this.userRepository = userRepository;
		this.loyaltyRepository = loyaltyRepository;
		this.ticketRepository = ticketRepository;
		this.entityManager = entityManager;
		this.props = props;
	}

	private UserAccount loadUser(Long userId) {
		Optional<UserAccount> optional = userRepository.findById(userId);
		if (optional.isEmpty()) {
			throw ApiException.unauthorized("Please sign in again.");
		}
		return optional.get();
	}

	@Override
	@Transactional
	public DtoMe.Loyalty join(Long userId) {
		UserAccount user = loadUser(userId);
		// ISA: Hibernate returns a LoyaltyAccount when the user already has a loyalty_account row
		if (user instanceof LoyaltyAccount) {
			throw ApiException.conflict("ALREADY_MEMBER", "You are already a member of the loyalty program.");
		}
		Passenger passenger = user.getPassenger();
		if (passenger == null) {
			throw ApiException.conflict("PASSENGER_DETAILS_REQUIRED",
					"Fill in your passenger details first. The membership is in that name.");
		}
		String holderName = passenger.getFirstName() + " " + passenger.getLastName();
		if (holderName.length() > 100) {
			holderName = holderName.substring(0, 100);
		}
		String memberNo = newMemberNo();

		// Hibernate cannot turn an existing UserAccount into a LoyaltyAccount (the entity type never
		// changes), so the subtype row is inserted directly. IGNORE: a second click at the same moment
		// finds the row already there and inserts nothing.
		int inserted = entityManager.createNativeQuery("""
				INSERT IGNORE INTO loyalty_account (user_id, member_no, holder_name, tier, miles_balance)
				VALUES (?1, ?2, ?3, 'BASIC', 0)""")
				.setParameter(1, userId)
				.setParameter(2, memberNo)
				.setParameter(3, holderName)
				.executeUpdate();
		if (inserted == 0) {
			throw ApiException.conflict("ALREADY_MEMBER", "You are already a member of the loyalty program.");
		}
		// Miles count from now on: earlier flights are not credited
		return new DtoMe.Loyalty(memberNo, holderName, LoyaltyTier.BASIC, 0,
				props.loyalty().discountFor(LoyaltyTier.BASIC));
	}

	// FF + 8 digits, unique
	private String newMemberNo() {
		while (true) {
			String memberNo = "FF" + String.format("%08d", random.nextInt(100_000_000));
			if (!loyaltyRepository.existsByMemberNo(memberNo)) {
				return memberNo;
			}
		}
	}

	@Override
	@Transactional(readOnly = true)
	public List<DtoLoyaltyFlight> getMilesFlights(Long userId) {
		UserAccount user = loadUser(userId);
		List<DtoLoyaltyFlight> result = new ArrayList<>();
		if (!(user instanceof LoyaltyAccount) || user.getPassenger() == null) {
			return result;
		}
		for (Object[] row : ticketRepository.findOwnFlights(userId, user.getPassenger().getPassengerId(),
				TicketStatus.BOARDED)) {
			result.add(new DtoLoyaltyFlight((String) row[0], (LocalDate) row[1], (String) row[2], (String) row[3],
					(Integer) row[4]));
		}
		return result;
	}

	@Override
	@Transactional
	public void creditMiles(List<Ticket> boardedTickets) {
		// The members among the booking holders, with one query
		Set<Long> userIds = new HashSet<>();
		for (Ticket t : boardedTickets) {
			userIds.add(t.getPassengerReservation().getReservation().getUser().getUserId());
		}
		Map<Long, LoyaltyAccount> members = new HashMap<>();
		for (LoyaltyAccount member : loyaltyRepository.findAllById(userIds)) {
			members.put(member.getUserId(), member);
		}

		for (Ticket t : boardedTickets) {
			LoyaltyAccount member = members.get(t.getPassengerReservation().getReservation().getUser().getUserId());
			if (member == null || member.getPassenger() == null) {
				continue;
			}
			// Only the account holder's own ticket earns miles, not the people they booked for
			if (!member.getPassenger().getPassengerId().equals(t.getPassengerReservation().getId().getPassengerId())) {
				continue;
			}
			int miles = t.getFlight().getRoute().getDistanceMiles();
			member.setMilesBalance(member.getMilesBalance() + miles);
			LoyaltyTier earned = tierFor(member.getMilesBalance());
			// The tier rises with the balance and never drops
			if (earned.ordinal() > member.getTier().ordinal()) {
				member.setTier(earned);
			}
		}
	}

	private LoyaltyTier tierFor(int miles) {
		AppProperties.Loyalty rules = props.loyalty();
		if (miles >= rules.platinumMiles()) {
			return LoyaltyTier.PLATINUM;
		}
		if (miles >= rules.goldMiles()) {
			return LoyaltyTier.GOLD;
		}
		if (miles >= rules.silverMiles()) {
			return LoyaltyTier.SILVER;
		}
		return LoyaltyTier.BASIC;
	}
}
