package com.bookmyevent.bookingservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.bookmyevent.bookingservice.entity.BookingStatus;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class Dtos {

	public record CreateBookingRequest(@NotNull Long showId, @NotEmpty @Size(max = 10) List<String> seatNumbers) {
	}

	public record BookingResponse(Long id, Long showId, List<String> seatNumbers, BigDecimal amount,
			BookingStatus status, String paymentId, String failureReason, LocalDateTime createdAt) {
	}

	/** What event-service returns from POST /shows/{id}/holds/checkout */
	public record CheckoutResponse(Long showId, List<String> seatNumbers, BigDecimal totalAmount, LocalDateTime holdExpiresAt) {
	}

	private Dtos() {
	}
}
