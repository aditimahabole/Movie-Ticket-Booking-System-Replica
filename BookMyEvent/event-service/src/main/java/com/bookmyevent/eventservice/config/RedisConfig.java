package com.bookmyevent.eventservice.config;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis is used for 3 things in this service:
 *  1. CACHE         - @Cacheable on read-heavy, rarely-changing data (event details)
 *  2. DISTRIBUTED LOCK - SET NX PX per seat, shared by ALL instances (see SeatLockService)
 *  3. RATE LIMITING - INCR + EXPIRE counters per user (see RateLimiter)
 *
 * The connection itself (host/port/pool) is auto-configured from spring.data.redis.* properties.
 */
@Configuration
@EnableCaching // turns on @Cacheable / @CachePut / @CacheEvict
public class RedisConfig implements CachingConfigurer {

	private static final Logger log = LoggerFactory.getLogger(RedisConfig.class);

	public static final String EVENTS_CACHE = "events";

	/**
	 * A cache is an OPTIMIZATION, never a dependency.
	 * By default, if Redis is down, @Cacheable throws -> 500. This handler logs and continues,
	 * so the method simply runs against the DB (slower, but the site stays up).
	 */
	@Override
	public CacheErrorHandler errorHandler() {
		return new CacheErrorHandler() {
			@Override
			public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
				log.warn("Cache GET failed ({}::{}), using DB: {}", cache.getName(), key, e.getMessage());
			}

			@Override
			public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
				log.warn("Cache PUT failed ({}::{}): {}", cache.getName(), key, e.getMessage());
			}

			@Override
			public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
				// Risk: stale entry may survive until its TTL expires -> that's why we set a TTL
				log.warn("Cache EVICT failed ({}::{}), entry expires via TTL: {}", cache.getName(), key, e.getMessage());
			}

			@Override
			public void handleCacheClearError(RuntimeException e, Cache cache) {
				log.warn("Cache CLEAR failed ({}): {}", cache.getName(), e.getMessage());
			}
		};
	}

	@Bean
	public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
		RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
				// Keys readable in redis-cli, e.g. "events::1"
				.serializeKeysWith(SerializationPair.fromSerializer(new StringRedisSerializer()))
				// Values: Java serialization (cached DTOs implement Serializable)
				.serializeValuesWith(SerializationPair.fromSerializer(RedisSerializer.java()))
				// Never cache null -> a missing event is not remembered as "missing"
				.disableCachingNullValues()
				// TTL = safety net: even if an eviction is missed, stale data dies after this
				.entryTtl(Duration.ofMinutes(5));

		return RedisCacheManager.builder(connectionFactory)
				.cacheDefaults(defaults)
				// Event details change rarely -> longer TTL
				.withCacheConfiguration(EVENTS_CACHE, defaults.entryTtl(Duration.ofMinutes(10)))
				.build();
	}
}
