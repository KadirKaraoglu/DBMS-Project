package com.dbmsproject.airline_reservation_system.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.dbmsproject.airline_reservation_system.entities.LoyaltyAccount;

// ISA subtype: findAllById only returns users that have a loyalty_account row
@Repository
public interface ILoyaltyAccountRepository extends JpaRepository<LoyaltyAccount, Long> {

	boolean existsByMemberNo(String memberNo);
}
