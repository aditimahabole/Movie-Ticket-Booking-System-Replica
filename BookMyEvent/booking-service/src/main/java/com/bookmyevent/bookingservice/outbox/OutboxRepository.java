package com.bookmyevent.bookingservice.outbox;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

	// Oldest first -> preserves the order in which events happened
	List<OutboxEvent> findTop100BySentAtIsNullOrderByIdAsc();
}
