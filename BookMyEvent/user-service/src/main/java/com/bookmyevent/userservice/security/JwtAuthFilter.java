package com.bookmyevent.userservice.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Runs ONCE for every HTTP request, BEFORE the controller.
 *
 * Flow:
 *  1. Read header "Authorization: Bearer <token>"
 *  2. Validate token (signature + expiry) - no DB call needed (stateless!)
 *  3. If valid, put the user into SecurityContext -> Spring treats request as authenticated
 *  4. Continue the chain. If no/invalid token, Spring Security later returns 401 for protected URLs.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

	private static final String PREFIX = "Bearer ";
	private final JwtService jwtService;

	public JwtAuthFilter(JwtService jwtService) {
		this.jwtService = jwtService;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request,
	                                HttpServletResponse response,
	                                FilterChain chain) throws ServletException, IOException {

		String header = request.getHeader("Authorization");

		if (header != null && header.startsWith(PREFIX)) {
			String token = header.substring(PREFIX.length());

			if (jwtService.isValid(token)) {
				String email = jwtService.extractEmail(token);
				// principal = email, credentials = null (already verified), authorities = roles (none yet)
				var auth = new UsernamePasswordAuthenticationToken(email, null, List.of());
				SecurityContextHolder.getContext().setAuthentication(auth);
			}
		}

		chain.doFilter(request, response); // ALWAYS pass the request along
	}
}
