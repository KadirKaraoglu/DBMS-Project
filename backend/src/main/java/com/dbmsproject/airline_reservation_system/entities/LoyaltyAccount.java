package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Subtype of UserAccount: user_id is both the primary key and the foreign key to user_account
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "loyalty_account")
@PrimaryKeyJoinColumn(name = "user_id")
public class LoyaltyAccount extends UserAccount {

	@Column(name = "member_no")
	private String memberNo;

	@Column(name = "holder_name")
	private String holderName;

	@Enumerated(EnumType.STRING)
	@Column(name = "tier")
	private LoyaltyTier tier = LoyaltyTier.BASIC;

	@Column(name = "miles_balance")
	private Integer milesBalance = 0;
}
