package com.bookmyevent.eventservice.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bookmyevent.eventservice.entity.Show;

public interface ShowRepository extends JpaRepository<Show, Long> {

	// "Event_Id" -> navigate show.event.id without loading the Event
	List<Show> findByEvent_IdOrderByStartTimeAsc(Long eventId);
}
