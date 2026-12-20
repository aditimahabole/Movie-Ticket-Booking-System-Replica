package com.bookmyevent.eventservice.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bookmyevent.eventservice.dto.EventRequest;
import com.bookmyevent.eventservice.dto.EventResponse;
import com.bookmyevent.eventservice.dto.PageResponse;
import com.bookmyevent.eventservice.entity.EventCategory;
import com.bookmyevent.eventservice.service.EventService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

	private final EventService eventService;

	public EventController(EventService eventService) {
		this.eventService = eventService;
	}

	// POST /api/v1/events  (needs token)
	@PostMapping
	public ResponseEntity<EventResponse> create(@Valid @RequestBody EventRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(eventService.create(request));
	}

	// GET /api/v1/events/1  (public)
	@GetMapping("/{id}")
	public ResponseEntity<EventResponse> getById(@PathVariable Long id) {
		return ResponseEntity.ok(eventService.getById(id));
	}

	// GET /api/v1/events?city=Pune&category=MOVIE&page=0&size=10&sort=startTime,asc  (public)
	// @RequestParam(required=false) -> filter is optional
	// Pageable is built automatically from page/size/sort params; @PageableDefault sets defaults
	@GetMapping
	public ResponseEntity<PageResponse<EventResponse>> search(
			@RequestParam(required = false) String city,
			@RequestParam(required = false) EventCategory category,
			@PageableDefault(size = 10, sort = "startTime", direction = Sort.Direction.ASC) Pageable pageable) {
		return ResponseEntity.ok(eventService.search(city, category, pageable));
	}

	// PUT /api/v1/events/1  (needs token) - full replacement of fields
	@PutMapping("/{id}")
	public ResponseEntity<EventResponse> update(@PathVariable Long id, @Valid @RequestBody EventRequest request) {
		return ResponseEntity.ok(eventService.update(id, request));
	}

	// DELETE /api/v1/events/1  (needs token) -> 204 No Content
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@PathVariable Long id) {
		eventService.delete(id);
		return ResponseEntity.noContent().build();
	}
}
