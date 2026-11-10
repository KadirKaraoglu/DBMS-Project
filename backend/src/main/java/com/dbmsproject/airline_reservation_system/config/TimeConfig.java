package com.dbmsproject.airline_reservation_system.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Every "now" in the application comes from this clock. All times are Texas time (US Central):
 * DATETIME columns hold Central Time and the API shows them as CT.
 */
@Configuration
public class TimeConfig {

	public static final ZoneId ZONE = ZoneId.of("America/Chicago");

	@Bean
	Clock clock() {
		return Clock.system(ZONE);
	}
}
