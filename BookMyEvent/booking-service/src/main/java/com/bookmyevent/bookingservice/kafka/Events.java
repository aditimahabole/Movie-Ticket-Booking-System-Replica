package com.bookmyevent.bookingservice.kafka;

import java.math.BigDecimal;
import java.util.List;

/**
 * Event payloads (sent as JSON strings). Events are FACTS in past tense: "BookingCreated", not "CreateBooking".
 * Keep them small and stable - other teams depend on this shape.
 */
public final class Events {

	public record BookingCreatedEvent(Long bookingId, Long userId, Long showId, BigDecimal amount) {
	}

	public record PaymentResultEvent(Long bookingId, String status, String paymentId, String reason) {
		public boolean success() {
			return "SUCCESS".equals(status);
		}
	}

	public record BookingFinalizedEvent(Long bookingId, Long showId, Long userId, List<String> seatNumbers, String status) {
	}

	private Events() {
	}
}
