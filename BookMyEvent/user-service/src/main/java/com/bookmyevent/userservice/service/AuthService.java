package com.bookmyevent.userservice.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bookmyevent.userservice.dto.LoginRequest;
import com.bookmyevent.userservice.dto.LoginResponse;
import com.bookmyevent.userservice.entity.User;
import com.bookmyevent.userservice.exception.InvalidCredentialsException;
import com.bookmyevent.userservice.repository.UserRepository;
import com.bookmyevent.userservice.security.JwtService;

@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final long expirationMs;

	public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
	                   JwtService jwtService, @Value("${jwt.expiration-ms}") long expirationMs) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.expirationMs = expirationMs;
	}

	@Transactional(readOnly = true)
	public LoginResponse login(LoginRequest request) {
		// 1. Find user (same exception as wrong password -> no user enumeration)
		User user = userRepository.findByEmail(request.email())
				.orElseThrow(InvalidCredentialsException::new); // method reference = () -> new InvalidCredentialsException()

		// 2. matches(raw, hash): BCrypt re-hashes raw with the salt stored inside the hash and compares.
		//    We can NEVER decrypt the hash - hashing is one-way.
		if (!passwordEncoder.matches(request.password(), user.getPassword())) {
			throw new InvalidCredentialsException();
		}

		// 3. Issue token
		String token = jwtService.generateToken(user.getId(), user.getEmail());
		return new LoginResponse(token, "Bearer", expirationMs);
	}
}
