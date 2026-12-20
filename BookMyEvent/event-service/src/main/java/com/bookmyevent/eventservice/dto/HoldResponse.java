package com.bookmyevent.eventservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record HoldResponse(Long showId, List<String> seatNumbers, BigDecimal totalAmount, LocalDateTime holdExpiresAt) {
}
