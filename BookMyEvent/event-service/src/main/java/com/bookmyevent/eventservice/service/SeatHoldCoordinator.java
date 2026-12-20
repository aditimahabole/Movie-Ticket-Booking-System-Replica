package com.bookmyevent.eventservice.service;

import java.time.Duration;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.bookmyevent.eventservice.dto.HoldResponse;
import com.bookmyevent.eventservice.redis.RateLimiter;
import com.bookmyevent.eventservice.redis.SeatLockService;
import com.bookmyevent.eventservice.redis.SeatLockService.SeatLock;

/**
 * Orchestrates a seat hold. Deliberately NOT @Transactional.
 *
 * Order matters:
 *   1. Rate limit        (Redis INCR)    -> abusive clients stopped before any work
 *   2. Lock seats        (Redis SET NX)  -> losers of a race rejected in ~1ms, never touch the DB
 *   3. DB transaction    (SeatHoldService.hold, @Transactional) -> COMMITS when it returns
 *   4. Release lock      (finally)       -> only AFTER the commit
 *
 * Why outside the transaction? If we released the lock inside the @Transactional method,
 * the lock would be gone BEFORE the commit -> another request could read the old (uncommitted) state.
 *
 * Defense in depth: even if Redis fails, @Version in the DB still prevents double booking.
 */
@Service
public class SeatHoldCoordinator {

	private final RateLimiter rateLimiter;
	private final SeatLockService seatLockService;
	private final SeatHoldService seatHoldService;
	private final int holdLimitPerMinute;

	public SeatHoldCoordinator(RateLimiter rateLimiter, SeatLockService seatLockService,
	                           SeatHoldService seatHoldService,
	                           @Value("${booking.hold-rate-limit-per-minute:20}") int holdLimitPerMinute) {
		this.rateLimiter = rateLimiter;
		this.seatLockService = seatLockService;
		this.seatHoldService = seatHoldService;
		this.holdLimitPerMinute = holdLimitPerMinute;
	}

	public HoldResponse hold(Long showId, List<String> seatNumbers, Long userId) {
		rateLimiter.check("hold", userId, holdLimitPerMinute, Duration.ofMinutes(1));

		SeatLock lock = seatLockService.lockAll(showId, seatNumbers);
		try {
			return seatHoldService.hold(showId, seatNumbers, userId);
		} finally {
			seatLockService.release(lock);
		}
	}
}
