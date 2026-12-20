package com.bookmyevent.userservice.dto;

// tokenType "Bearer" tells the client how to send it: Authorization: Bearer <accessToken>
public record LoginResponse(String accessToken, String tokenType, long expiresInMs) {
}
