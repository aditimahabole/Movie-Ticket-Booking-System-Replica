package com.bookmyevent.bookingservice.controller;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bookmyevent.bookingservice.dto.Dtos.BookingResponse;
import com.bookmyevent.bookingservice.dto.Dtos.CreateBookingRequest;
import com.bookmyevent.bookingservice.security.AuthUser;
import com.bookmyevent.bookingservice.service.BookingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/bookings")
public class BookingController {

	private final BookingService bookingService;

	public BookingController(BookingService bookingService) {
		this.bookingService = bookingService;
	}

	/**
	 * 202 ACCEPTED (not 201): the booking is created but NOT finished - payment happens asynchronously.
	 * The client polls GET /bookings/{id} (or later gets a push notification) to see CONFIRMED/FAILED.
	 */
	@PostMapping
	public ResponseEntity<BookingResponse> create(@RequestHeader("Idempotency-Key") String idempotencyKey,
	                                              @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
	                                              @Valid @RequestBody CreateBookingRequest request,
	                                              @AuthenticationPrincipal AuthUser user) {
		return ResponseEntity.status(HttpStatus.ACCEPTED)
				.body(bookingService.create(user, authorization, idempotencyKey, request));
	}

	@GetMapping("/{id}")
	public ResponseEntity<BookingResponse> get(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
		return ResponseEntity.ok(bookingService.getForUser(id, user.userId()));
	}

	@GetMapping
	public ResponseEntity<List<BookingResponse>> mine(@AuthenticationPrincipal AuthUser user) {
		return ResponseEntity.ok(bookingService.listForUser(user.userId()));
	}
}
