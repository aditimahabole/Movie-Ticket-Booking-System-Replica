package com.bookmyevent.userservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpStatus;

import com.bookmyevent.userservice.security.JwtAuthFilter;

@Configuration
public class SecurityConfig {

	private final JwtAuthFilter jwtAuthFilter;

	public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
		this.jwtAuthFilter = jwtAuthFilter;
	}

	// Interface type -> could swap BCrypt for Argon2 without touching UserService (Dependency Inversion)
	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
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
				.requestMatchers(HttpMethod.POST, "/api/v1/users").permitAll()   // register = public
				.requestMatchers("/api/v1/auth/**").permitAll()                   // login = public
				.requestMatchers("/h2-console/**").permitAll()                    // dev DB console
				.anyRequest().authenticated())                                     // everything else needs a token

			// No token / bad token -> clean 401 instead of a login page
			.exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))

			// H2 console uses frames
			.headers(h -> h.frameOptions(f -> f.sameOrigin()))

			// Run our JWT filter before Spring's default username/password filter
			.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

		return http.build();
	}
}
