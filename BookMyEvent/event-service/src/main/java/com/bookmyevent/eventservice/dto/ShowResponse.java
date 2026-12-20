package com.bookmyevent.eventservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ShowResponse(
		Long id,
		Long eventId,
		LocalDateTime startTime,
		String screenName,
		BigDecimal silverPrice,
		BigDecimal goldPrice,
		BigDecimal platinumPrice,
		Integer totalSeats,
		long availableSeats) {
}
