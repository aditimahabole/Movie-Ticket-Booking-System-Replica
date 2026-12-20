package com.bookmyevent.userservice.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bookmyevent.userservice.dto.UserRequest;
import com.bookmyevent.userservice.dto.UserResponse;
import com.bookmyevent.userservice.entity.User;
import com.bookmyevent.userservice.exception.DuplicateEmailException;
import com.bookmyevent.userservice.exception.UserNotFoundException;
import com.bookmyevent.userservice.repository.UserRepository;

@Service
public class UserService {
	private final UserRepository userRepository;
        private final PasswordEncoder passwordEncoder;
	
	public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
	}
	
	// @Transactional: whole method = ONE DB transaction (all succeeds or all rolls back)	
	@Transactional	
	public UserResponse register(UserRequest userRequest) {
		// 1. Fail fast: reject duplicate emails before touching the DB with an insert.
		//    findByEmail returns Optional<User>; isPresent() = "a user was found".
		if (userRepository.findByEmail(userRequest.email()).isPresent()) {
			throw new DuplicateEmailException(userRequest.email());
		}

		// 2. Map DTO -> Entity. Records use accessor methods: email(), not getEmail().
		User user = new User();
		user.setName(userRequest.name());
		user.setEmail(userRequest.email());
		// NEVER store plain text: store a one-way BCrypt hash (e.g. $2a$10$...)
        user.setPassword(passwordEncoder.encode(userRequest.password()));

		// save() runs INSERT, triggers @PrePersist (sets createdAt), returns entity WITH generated id.
		User savedUser = userRepository.save(user);

		// 3. Map Entity -> Response DTO (password is never exposed).
		return toResponse(savedUser);
	}
	
	// readOnly: Hibernate skips dirty-checking -> faster reads	
	@Transactional(readOnly = true)	
	public UserResponse getById(Long id) {
		// findById returns Optional<User>.
		// orElseThrow: return the User if present, otherwise throw the exception from the lambda.
		User user = userRepository.findById(id)
				.orElseThrow(() -> new UserNotFoundException(id));
		return toResponse(user);
	}
	
	// private: only this class needs it (helper / mapper method)
	private UserResponse toResponse(User u) {
		return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getCreatedAt());
	}

}
