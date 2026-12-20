package com.bookmyevent.userservice.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Creates and validates JWT tokens.
 *
 * JWT = header.payload.signature (each Base64URL-encoded)
 *  - payload ("claims"): who the user is (sub = email), when issued, when it expires
 *  - signature: HMAC-SHA256(header + payload, SECRET). If anyone edits the payload,
 *    the signature no longer matches -> token rejected. Payload is NOT encrypted,
 *    so never put passwords/secrets inside it.
 */
@Service
public class JwtService {

	private final SecretKey key;
	private final long expirationMs;

	// @Value reads from application.properties (which reads from env variables)
	public JwtService(@Value("${jwt.secret}") String secret,
	                  @Value("${jwt.expiration-ms}") long expirationMs) {
		// HS256 needs a key of at least 256 bits = 32 bytes
		this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
		this.expirationMs = expirationMs;
	}

	public String generateToken(Long userId, String email) {
		Date now = new Date();
		return Jwts.builder()
				.subject(email)                    // "sub" claim: who this token belongs to
				.claim("userId", userId)           // custom claim: other services can read it without a DB call
				.issuedAt(now)                     // "iat"
				.expiration(new Date(now.getTime() + expirationMs)) // "exp": short-lived = less damage if stolen
				.signWith(key)                     // sign with HMAC-SHA256
				.compact();                        // build the "xxx.yyy.zzz" string
	}

	/** Verifies signature + expiry. Throws JwtException if invalid. */
	public Claims parseClaims(String token) {
		return Jwts.parser()
				.verifyWith(key)
				.build()
				.parseSignedClaims(token)
				.getPayload();
	}

	public String extractEmail(String token) {
		return parseClaims(token).getSubject();
	}

	public boolean isValid(String token) {
		try {
			parseClaims(token);
			return true;
		} catch (JwtException | IllegalArgumentException e) {
			return false; // tampered, expired, or malformed
		}
	}
}
