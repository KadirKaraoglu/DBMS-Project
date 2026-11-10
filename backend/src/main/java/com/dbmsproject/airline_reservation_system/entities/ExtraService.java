package com.dbmsproject.airline_reservation_system.entities;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "extra_service")
public class ExtraService {

	@Id
	@Column(name = "service_code")
	private String serviceCode;

	@Column(name = "name")
	private String name;

	@Column(name = "unit_price")
	private BigDecimal unitPrice;
}
