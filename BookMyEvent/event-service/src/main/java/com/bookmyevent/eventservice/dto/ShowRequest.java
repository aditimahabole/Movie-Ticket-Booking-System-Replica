package com.bookmyevent.eventservice.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Create a show + auto-generate its seat map.
 * Example layout: rows=10, seatsPerRow=12 -> A1..J12 (120 seats).
 * First silverRows rows are SILVER, next goldRows are GOLD, rest PLATINUM.
 */
public record ShowRequest(
		@NotNull @Future LocalDateTime startTime,
		@NotBlank String screenName,
		@NotNull @Valid Pricing pricing,
		@NotNull @Valid Layout layout) {

	public record Pricing(
			@NotNull @Positive BigDecimal silver,
			@NotNull @Positive BigDecimal gold,
			@NotNull @Positive BigDecimal platinum) {
	}

	public record Layout(
			@NotNull @Min(1) Integer rows,           // max 26 (A-Z), checked in service
			@NotNull @Min(1) Integer seatsPerRow,
			@NotNull @Min(0) Integer silverRows,
			@NotNull @Min(0) Integer goldRows) {
	}
}
