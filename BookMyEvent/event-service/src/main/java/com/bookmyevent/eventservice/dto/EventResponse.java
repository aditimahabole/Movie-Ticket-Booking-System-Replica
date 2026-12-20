package com.bookmyevent.eventservice.dto;

import java.time.LocalDateTime;

import com.bookmyevent.eventservice.entity.EventCategory;

public record EventResponse(
		Long id,
		String title,
		String description,
		EventCategory category,
		LocalDateTime startTime,
		Integer durationMinutes,
		String venueName,
		String city,
		String address,
		LocalDateTime createdAt) implements java.io.Serializable {  // Serializable -> can be stored in Redis cache
}
