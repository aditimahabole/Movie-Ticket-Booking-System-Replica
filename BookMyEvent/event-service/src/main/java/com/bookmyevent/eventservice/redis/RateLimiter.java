package com.bookmyevent.eventservice.redis;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import com.bookmyevent.eventservice.exception.RateLimitExceededException;

/**
 * FIXED-WINDOW RATE LIMITER in Redis.
 *
 * Key = rl:{action}:{userId}:{windowNumber}   (windowNumber = currentTime / windowSize)
 *   INCR key            -> atomic counter, shared by all instances
 *   EXPIRE key window   -> set on first hit so old windows clean themselves up
 *   count > limit       -> 429 Too Many Requests
 *
 * Trade-off: a burst at the edge of two windows can allow up to 2x limit.
 * Fix (if asked): sliding-window log (sorted set) or token bucket (Lua script).
 */
@Service
public class RateLimiter {

	private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);
	private final StringRedisTemplate redis;

	public RateLimiter(StringRedisTemplate redis) {
		this.redis = redis;
	}

	public void check(String action, Long userId, int limit, Duration window) {
		long windowSec = window.toSeconds();
		long windowNumber = System.currentTimeMillis() / 1000 / windowSec;
		String key = "rl:" + action + ":" + userId + ":" + windowNumber;
		try {
			Long count = redis.opsForValue().increment(key);
			if (count != null && count == 1) {
				redis.expire(key, window);
			}
			if (count != null && count > limit) {
				long retryAfter = windowSec - (System.currentTimeMillis() / 1000 % windowSec);
				throw new RateLimitExceededException(retryAfter);
			}
		} catch (DataAccessException e) {
			// FAIL-OPEN: if Redis is down we allow the request (availability over strictness).
			// A bank login endpoint might choose FAIL-CLOSED instead.
			log.warn("Rate limiter unavailable, allowing request: {}", e.getMessage());
		}
	}
}
