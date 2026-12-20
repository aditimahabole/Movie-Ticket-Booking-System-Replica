package com.bookmyevent.eventservice.service;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bookmyevent.eventservice.config.RedisConfig;
import com.bookmyevent.eventservice.dto.EventRequest;
import com.bookmyevent.eventservice.dto.EventResponse;
import com.bookmyevent.eventservice.dto.PageResponse;
import com.bookmyevent.eventservice.entity.Event;
import com.bookmyevent.eventservice.entity.EventCategory;
import com.bookmyevent.eventservice.entity.Venue;
import com.bookmyevent.eventservice.exception.EventNotFoundException;
import com.bookmyevent.eventservice.repository.EventRepository;

@Service
public class EventService {

	private final EventRepository eventRepository;

	public EventService(EventRepository eventRepository) {
		this.eventRepository = eventRepository;
	}

	@Transactional
	public EventResponse create(EventRequest req) {
		Event event = new Event();
		apply(event, req);
		return toResponse(eventRepository.save(event));
	}

	/**
	 * CACHE-ASIDE: first call -> DB, result stored in Redis as "events::{id}".
	 * Next calls -> served from Redis (~1ms), DB not touched.
	 */
	@Cacheable(cacheNames = RedisConfig.EVENTS_CACHE, key = "#id")
	@Transactional(readOnly = true)
	public EventResponse getById(Long id) {
		return toResponse(findOrThrow(id));
	}

	/**
	 * Optional filters: pick the right query depending on which filters were given.
	 * Page.map() converts each Event -> EventResponse while keeping page info.
	 */
	@Transactional(readOnly = true)
	public PageResponse<EventResponse> search(String city, EventCategory category, Pageable pageable) {
		Page<Event> page;
		if (city != null && category != null) {
			page = eventRepository.findByVenue_CityIgnoreCaseAndCategory(city, category, pageable);
		} else if (city != null) {
			page = eventRepository.findByVenue_CityIgnoreCase(city, pageable);
		} else if (category != null) {
			page = eventRepository.findByCategory(category, pageable);
		} else {
			page = eventRepository.findAll(pageable);
		}
		return PageResponse.from(page.map(this::toResponse)); // method reference = e -> toResponse(e)
	}

	/**
	 * No save() call needed: inside a transaction, JPA tracks loaded entities ("dirty checking")
	 * and issues the UPDATE automatically at commit.
	 * @CachePut: always runs the method, then overwrites the cache with the fresh result (no stale reads).
	 */
	@CachePut(cacheNames = RedisConfig.EVENTS_CACHE, key = "#id")
	@Transactional
	public EventResponse update(Long id, EventRequest req) {
		Event event = findOrThrow(id);
		apply(event, req);
		return toResponse(event);
	}

	// @CacheEvict: remove the entry so deleted events are not served from cache
	@CacheEvict(cacheNames = RedisConfig.EVENTS_CACHE, key = "#id")
	@Transactional
	public void delete(Long id) {
		eventRepository.delete(findOrThrow(id));
	}

	// ---------- helpers (DRY: used by create and update) ----------

	private Event findOrThrow(Long id) {
		return eventRepository.findById(id).orElseThrow(() -> new EventNotFoundException(id));
	}

	private void apply(Event e, EventRequest r) {
		e.setTitle(r.title());
		e.setDescription(r.description());
		e.setCategory(r.category());
		e.setStartTime(r.startTime());
		e.setDurationMinutes(r.durationMinutes());
		e.setVenue(new Venue(r.venueName(), r.city(), r.address()));
	}

	private EventResponse toResponse(Event e) {
		Venue v = e.getVenue();
		return new EventResponse(e.getId(), e.getTitle(), e.getDescription(), e.getCategory(),
				e.getStartTime(), e.getDurationMinutes(),
				v.getName(), v.getCity(), v.getAddress(), e.getCreatedAt());
	}
}
