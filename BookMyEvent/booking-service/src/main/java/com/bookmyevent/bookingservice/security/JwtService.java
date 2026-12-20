package com.bookmyevent.bookingservice.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * VALIDATES tokens only. Tokens are ISSUED by user-service (single source of truth for identity).
 * Same secret -> signature check passes -> no network call to user-service needed.
 */
@Service
public class JwtService {

	private final SecretKey key;

	public JwtService(@Value("${jwt.secret}") String secret) {
		this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
	}

	/** Returns the user if the token is valid (signature + expiry), otherwise null. */
	public AuthUser authenticate(String token) {
		try {
			Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
			Long userId = claims.get("userId", Long.class);
			return new AuthUser(userId, claims.getSubject());
		} catch (JwtException | IllegalArgumentException e) {
			return null; // tampered, expired, or malformed
		}
	}
}
