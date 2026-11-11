package com.dbmsproject.airline_reservation_system.config;

import java.io.IOException;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.dbmsproject.airline_reservation_system.security.JwtAuthFilter;
import com.dbmsproject.airline_reservation_system.security.JwtService;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Who may call what. Public: sign-up, login and everything the search needs.
 * /api/admin/** needs the ADMIN role, every other /api path a signed-in user.
 * Which reservation belongs to whom is checked in the services (a customer only sees their own).
 */
@Configuration
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService) throws Exception {
		return http
				// Auth uses the JWT Authorization header, no cookies, so CSRF protection is not needed
				.csrf(AbstractHttpConfigurer::disable)
				// Uses the corsConfigurationSource bean below
				.cors(Customizer.withDefaults())
				// Stateless: no server-side session
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.POST, "/api/auth/**").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/airports", "/api/cabin-classes", "/api/extra-services",
								"/api/routes/popular", "/api/flights/search").permitAll()
						.requestMatchers("/api/admin/**").hasRole("ADMIN")
						.requestMatchers("/api/**").authenticated()
						// Swagger UI, actuator health, error page
						.anyRequest().permitAll())
				// Not a @Component on purpose: Spring Boot would also register it as a plain servlet filter
				.addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class)
				// Same error JSON as every other error (API.md, "Errors")
				.exceptionHandling(ex -> ex
						.authenticationEntryPoint((req, res, e) -> writeError(res, 401, "UNAUTHORIZED",
								"Please sign in to continue."))
						.accessDeniedHandler((req, res, e) -> writeError(res, 403, "FORBIDDEN",
								"You do not have access to this page.")))
				.build();
	}

	private static void writeError(HttpServletResponse res, int status, String code, String message) throws IOException {
		res.setStatus(status);
		res.setContentType(MediaType.APPLICATION_JSON_VALUE);
		res.setCharacterEncoding("UTF-8");
		res.getWriter().write("{\"status\":" + status + ",\"code\":\"" + code + "\",\"message\":\"" + message
				+ "\",\"fieldErrors\":[]}");
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/** The frontend runs on a separate origin (Live Server), so only that origin is allowed. */
	@Bean
	CorsConfigurationSource corsConfigurationSource(@Value("${app.frontend-url}") String frontendUrl) {
		CorsConfiguration config = new CorsConfiguration();
		config.setAllowedOrigins(List.of(frontendUrl));
		config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
		config.setAllowedHeaders(List.of("Authorization", "Content-Type"));

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", config);
		return source;
	}
}
