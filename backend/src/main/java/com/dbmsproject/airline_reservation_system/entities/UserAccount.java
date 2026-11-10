package com.dbmsproject.airline_reservation_system.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// ISA: a LoyaltyAccount is a UserAccount with its own table (loyalty_account)
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "user_account")
@Inheritance(strategy = InheritanceType.JOINED)
public class UserAccount {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "user_id")
	private Long userId;

	@Column(name = "email")
	private String email;

	// Null for users who signed up with Google
	@Column(name = "password_hash")
	private String passwordHash;

	// Same default as the column; Hibernate would otherwise insert null
	@Enumerated(EnumType.STRING)
	@Column(name = "role")
	private RoleType role = RoleType.CUSTOMER;

	// Has account (1:1): null until the user fills in their passenger details
	@OneToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "passenger_id")
	private Passenger passenger;
}
