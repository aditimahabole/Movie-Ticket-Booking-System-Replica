package com.bookmyevent.eventservice.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bookmyevent.eventservice.dto.HoldRequest;
import com.bookmyevent.eventservice.dto.HoldResponse;
import com.bookmyevent.eventservice.dto.SeatResponse;
import com.bookmyevent.eventservice.dto.ShowRequest;
import com.bookmyevent.eventservice.dto.ShowResponse;
import com.bookmyevent.eventservice.security.AuthUser;
import com.bookmyevent.eventservice.service.SeatHoldCoordinator;
import com.bookmyevent.eventservice.service.SeatHoldService;
import com.bookmyevent.eventservice.service.ShowService;

import jakarta.validation.Valid;

/**
 * Nested resource design:
 *   POST /api/v1/events/{eventId}/shows      create show for an event
 *   GET  /api/v1/events/{eventId}/shows      list shows of an event
 *   GET  /api/v1/shows/{showId}              show details
 *   GET  /api/v1/shows/{showId}/seats        seat map
 *   POST /api/v1/shows/{showId}/holds        hold seats (logged in)
 *   DELETE /api/v1/shows/{showId}/holds      release my held seats
 */
@RestController
@RequestMapping("/api/v1")
public class ShowController {

	private final ShowService showService;
	private final SeatHoldService seatHoldService;
	private final SeatHoldCoordinator seatHoldCoordinator;

	public ShowController(ShowService showService, SeatHoldService seatHoldService,
	                      SeatHoldCoordinator seatHoldCoordinator) {
		this.showService = showService;
		this.seatHoldService = seatHoldService;
		this.seatHoldCoordinator = seatHoldCoordinator;
	}

	@PostMapping("/events/{eventId}/shows")
	public ResponseEntity<ShowResponse> create(@PathVariable Long eventId, @Valid @RequestBody ShowRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(showService.create(eventId, request));
	}

	@GetMapping("/events/{eventId}/shows")
	public ResponseEntity<List<ShowResponse>> listForEvent(@PathVariable Long eventId) {
		return ResponseEntity.ok(showService.listForEvent(eventId));
	}

	@GetMapping("/shows/{showId}")
	public ResponseEntity<ShowResponse> getShow(@PathVariable Long showId) {
		return ResponseEntity.ok(showService.getById(showId));
	}

	@GetMapping("/shows/{showId}/seats")
	public ResponseEntity<List<SeatResponse>> seatMap(@PathVariable Long showId) {
		return ResponseEntity.ok(showService.seatMap(showId));
	}

	// @AuthenticationPrincipal -> the AuthUser our JwtAuthFilter put in SecurityContext.
	// userId comes from the SIGNED token, never from the request body (client can't fake it).
	@PostMapping("/shows/{showId}/holds")
	public ResponseEntity<HoldResponse> hold(@PathVariable Long showId, @Valid @RequestBody HoldRequest request,
	                                         @AuthenticationPrincipal AuthUser user) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(seatHoldCoordinator.hold(showId, request.seatNumbers(), user.userId()));
	}

	// Called by booking-service (service-to-service, with the user's JWT forwarded)
	@PostMapping("/shows/{showId}/holds/checkout")
	public ResponseEntity<HoldResponse> checkout(@PathVariable Long showId, @Valid @RequestBody HoldRequest request,
	                                             @AuthenticationPrincipal AuthUser user) {
		return ResponseEntity.ok(seatHoldService.checkout(showId, request.seatNumbers(), user.userId()));
	}

	@DeleteMapping("/shows/{showId}/holds")
	public ResponseEntity<Void> release(@PathVariable Long showId, @Valid @RequestBody HoldRequest request,
	                                    @AuthenticationPrincipal AuthUser user) {
		seatHoldService.release(showId, request.seatNumbers(), user.userId());
		return ResponseEntity.noContent().build();
	}
}
