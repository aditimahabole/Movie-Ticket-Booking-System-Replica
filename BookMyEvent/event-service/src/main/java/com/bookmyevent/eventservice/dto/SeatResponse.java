package com.bookmyevent.eventservice.dto;

import java.math.BigDecimal;

import com.bookmyevent.eventservice.entity.SeatCategory;
import com.bookmyevent.eventservice.entity.SeatStatus;

// Public seat map entry: never expose WHO holds a seat (privacy)
public record SeatResponse(String seatNumber, SeatCategory category, SeatStatus status, BigDecimal price) {
}
