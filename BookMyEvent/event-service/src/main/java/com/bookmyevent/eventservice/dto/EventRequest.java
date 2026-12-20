package com.bookmyevent.eventservice.dto;

import java.time.LocalDateTime;

import com.bookmyevent.eventservice.entity.EventCategory;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record EventRequest(
		@NotBlank String title,
		String description,
		@NotNull EventCategory category,
		@NotNull @Future LocalDateTime startTime,   // can't create events in the past
		@NotNull @Positive Integer durationMinutes,
		@NotBlank String venueName,
		@NotBlank String city,
		String address) {
}
