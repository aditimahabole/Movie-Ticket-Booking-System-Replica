package com.bookmyevent.eventservice.redis;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import com.bookmyevent.eventservice.exception.SeatUnavailableException;

/**
 * DISTRIBUTED LOCK on seats using Redis.
 *
 * Why? A Java "synchronized" lock only works inside ONE JVM. With 3 instances behind a load balancer,
 * each has its own lock -> useless. Redis is SHARED by all instances, so a key in Redis is a lock
 * that every instance respects.
 *
 * Acquire:  SET seatlock:{showId}:{seat} {ownerId} NX PX {ttl}
 *   NX  = only set if the key does NOT exist (atomic "check-and-set" -> only one caller wins)
 *   PX  = auto-expire in ms -> if the instance crashes while holding the lock, it frees itself (no deadlock)
 *   ownerId = random UUID -> only the owner can release it
 *
 * Release: Lua script "delete only if value == my ownerId" (atomic on the Redis server).
 *   Without the check: my lock expires, YOU acquire it, then I call DEL and delete YOUR lock.
 */
@Service
public class SeatLockService {

	private static final Logger log = LoggerFactory.getLogger(SeatLockService.class);

	private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>("""
			local released = 0
			for i, key in ipairs(KEYS) do
			  if redis.call('GET', key) == ARGV[1] then
			    released = released + redis.call('DEL', key)
			  end
			end
			return released
			""", Long.class);

	private final StringRedisTemplate redis;
	private final Duration lockTtl;

	public SeatLockService(StringRedisTemplate redis, @Value("${booking.lock-ttl-ms:10000}") long lockTtlMs) {
		this.redis = redis;
		this.lockTtl = Duration.ofMillis(lockTtlMs);
	}

	/** Handle returned to the caller; must be released in a finally block. */
	public record SeatLock(List<String> keys, String owner) {
		static SeatLock none() {
			return new SeatLock(List.of(), "");
		}
	}

	/**
	 * Locks ALL seats or NONE.
	 * Seats are locked in SORTED order: two users asking for [A1,A2] and [A2,A1] always contend on A1 first,
	 * so they can't each grab one seat and block each other.
	 */
	public SeatLock lockAll(Long showId, List<String> seatNumbers) {
		String owner = UUID.randomUUID().toString();
		List<String> acquired = new ArrayList<>();
		try {
			for (String seat : seatNumbers.stream().sorted().toList()) {
				String key = "seatlock:" + showId + ":" + seat;
				Boolean ok = redis.opsForValue().setIfAbsent(key, owner, lockTtl); // SET NX PX
				if (!Boolean.TRUE.equals(ok)) {
					release(new SeatLock(acquired, owner)); // undo partial locks
					throw new SeatUnavailableException("Seat " + seat + " is being booked by another user, try again");
				}
				acquired.add(key);
			}
			return new SeatLock(acquired, owner);
		} catch (DataAccessException e) {
			// GRACEFUL DEGRADATION: Redis is down -> continue without the lock.
			// Correctness is still guaranteed by the DB (@Version optimistic locking); we only lose the fast-fail.
			log.warn("Redis unavailable, falling back to DB-only locking: {}", e.getMessage());
			release(new SeatLock(acquired, owner));
			return SeatLock.none();
		}
	}

	public void release(SeatLock lock) {
		if (lock.keys().isEmpty()) {
			return;
		}
		try {
			redis.execute(RELEASE_SCRIPT, lock.keys(), lock.owner());
		} catch (DataAccessException e) {
			// Not fatal: keys expire on their own after lockTtl
			log.warn("Could not release seat locks, they will expire: {}", e.getMessage());
		}
	}
}
