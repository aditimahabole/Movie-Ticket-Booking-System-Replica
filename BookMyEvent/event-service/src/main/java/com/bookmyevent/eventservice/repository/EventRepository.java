package com.bookmyevent.eventservice.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.bookmyevent.eventservice.entity.Event;
import com.bookmyevent.eventservice.entity.EventCategory;

public interface EventRepository extends JpaRepository<Event, Long> {

	// Derived queries + Pageable -> Spring adds LIMIT/OFFSET/ORDER BY and a COUNT query automatically.
	// "Venue_City" = navigate into the embedded venue's city field.
	Page<Event> findByVenue_CityIgnoreCase(String city, Pageable pageable);

	Page<Event> findByCategory(EventCategory category, Pageable pageable);

	Page<Event> findByVenue_CityIgnoreCaseAndCategory(String city, EventCategory category, Pageable pageable);
}
