package com.bookmyevent.eventservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpStatus;

import com.bookmyevent.eventservice.security.JwtAuthFilter;

@Configuration
public class SecurityConfig {

	private final JwtAuthFilter jwtAuthFilter;

	public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
		this.jwtAuthFilter = jwtAuthFilter;
	}

	/**
	 * Rules for every HTTP request.
	 */
	@Bean
	public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
			// CSRF protects cookie-based sessions. We use tokens in headers, so it's not needed.
			.csrf(AbstractHttpConfigurer::disable)

			// STATELESS: server keeps NO session. Each request proves itself with its JWT.
			// -> any instance behind a load balancer can serve any request (horizontal scaling)
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

			.authorizeHttpRequests(auth -> auth
				// Browsing is public: events, shows of an event, show details, seat map
				.requestMatchers(HttpMethod.GET, "/api/v1/events/**", "/api/v1/shows/**").permitAll()
				// Create/update/delete needs a valid token (later: ADMIN role only)
				.anyRequest().authenticated())

			// No token / bad token -> clean 401 instead of a login page
			.exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))

			// H2 console uses frames
			.headers(h -> h.frameOptions(f -> f.sameOrigin()))

			// Run our JWT filter before Spring's default username/password filter
			.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

		return http.build();
	}
}
