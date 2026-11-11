package com.dbmsproject.airline_reservation_system.dto;

import com.dbmsproject.airline_reservation_system.entities.LoyaltyTier;
import com.dbmsproject.airline_reservation_system.entities.RoleType;

// GET /me. passenger and loyalty are null until the user fills them in.
public record DtoMe(Long userId, String email, RoleType role, boolean hasPassword, DtoPassenger passenger,
		Loyalty loyalty) {

	public record Loyalty(String memberNo, String holderName, LoyaltyTier tier, int milesBalance,
			int extrasDiscountPercent) {
	}
}
