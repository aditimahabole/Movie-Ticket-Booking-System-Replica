package com.bookmyevent.bookingservice.security;

/**
 * The logged-in user, built from JWT claims. Stored as the "principal" in SecurityContext.
 * Controllers get it with @AuthenticationPrincipal AuthUser user.
 */
public record AuthUser(Long userId, String email) {
}
