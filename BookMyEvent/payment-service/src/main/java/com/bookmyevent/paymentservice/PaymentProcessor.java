package com.bookmyevent.paymentservice;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

/**
 * MOCK payment gateway driven entirely by Kafka (no REST API).
 *
 *   consume booking.created  ->  "charge" the card  ->  publish payment.result
 *
 * Rule for testing the saga: amount above payment.fail-above (default 5000) is DECLINED.
 *
 * IDEMPOTENT CONSUMER: Kafka is at-least-once, so the same BookingCreated may arrive twice.
 * Charging a customer twice is the worst possible bug -> we remember processed bookingIds in Redis
 * (SET NX with 24h TTL) and re-publish the STORED result instead of charging again.
 */
@Component
public class PaymentProcessor {

	private static final Logger log = LoggerFactory.getLogger(PaymentProcessor.class);
	static final String BOOKING_CREATED = "booking.created";
	static final String PAYMENT_RESULT = "payment.result";

	public record BookingCreatedEvent(Long bookingId, Long userId, Long showId, BigDecimal amount) {
	}

	public record PaymentResultEvent(Long bookingId, String status, String paymentId, String reason) {
	}

	private final KafkaTemplate<String, String> kafka;
	private final StringRedisTemplate redis;
	private final JsonMapper json;
	private final BigDecimal failAbove;

	public PaymentProcessor(KafkaTemplate<String, String> kafka, StringRedisTemplate redis, JsonMapper json,
	                        @Value("${payment.fail-above:5000}") BigDecimal failAbove) {
		this.kafka = kafka;
		this.redis = redis;
		this.json = json;
		this.failAbove = failAbove;
	}

	@KafkaListener(topics = BOOKING_CREATED, groupId = "payment-service")
	public void onBookingCreated(String payload) throws Exception {
		BookingCreatedEvent event = json.readValue(payload, BookingCreatedEvent.class);
		String dedupKey = "payment:processed:" + event.bookingId();

		String previous = redis.opsForValue().get(dedupKey);
		if (previous != null) {
			log.info("Duplicate BookingCreated for booking {} -> re-sending stored result, NOT charging again", event.bookingId());
			kafka.send(PAYMENT_RESULT, String.valueOf(event.bookingId()), previous).get();
			return;
		}

		PaymentResultEvent result = charge(event);
		String resultJson = json.writeValueAsString(result);

		// Remember BEFORE publishing: if we crash after this, the retry re-sends instead of re-charging
		redis.opsForValue().setIfAbsent(dedupKey, resultJson, Duration.ofHours(24));
		kafka.send(PAYMENT_RESULT, String.valueOf(event.bookingId()), resultJson).get();
		log.info("Payment for booking {} amount {} -> {}", event.bookingId(), event.amount(), result.status());
	}

	private PaymentResultEvent charge(BookingCreatedEvent event) {
		if (event.amount().compareTo(failAbove) > 0) {
			return new PaymentResultEvent(event.bookingId(), "FAILED", null, "Card declined: amount exceeds limit");
		}
		return new PaymentResultEvent(event.bookingId(), "SUCCESS", "pay_" + UUID.randomUUID(), null);
	}
}
