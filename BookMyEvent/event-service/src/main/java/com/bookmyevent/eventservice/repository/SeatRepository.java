package com.bookmyevent.eventservice.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bookmyevent.eventservice.entity.Seat;

public interface SeatRepository extends JpaRepository<Seat, Long> {

	List<Seat> findByShow_IdOrderBySeatNumberAsc(Long showId);

	List<Seat> findByShow_IdAndSeatNumberIn(Long showId, List<String> seatNumbers);

	/**
	 * Bulk cleanup: one UPDATE statement instead of loading thousands of rows into memory.
	 * @Modifying = this query changes data (not a SELECT).
	 * clearAutomatically = drop stale entities from the persistence context after the update.
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			UPDATE Seat s
			   SET s.status = com.bookmyevent.eventservice.entity.SeatStatus.AVAILABLE,
			       s.heldByUserId = null,
			       s.holdExpiresAt = null,
			       s.version = s.version + 1
			 WHERE s.status = com.bookmyevent.eventservice.entity.SeatStatus.HELD
			   AND s.holdExpiresAt < :now
			""")
	int releaseExpiredHolds(@Param("now") LocalDateTime now);
}
