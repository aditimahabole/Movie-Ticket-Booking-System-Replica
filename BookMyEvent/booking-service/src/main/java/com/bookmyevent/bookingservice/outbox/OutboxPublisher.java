package com.bookmyevent.bookingservice.outbox;

import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Polls the outbox every 500ms and publishes unsent rows to Kafka.
 *
 * Guarantees AT-LEAST-ONCE: if we crash after Kafka accepted the message but before markSent() commits,
 * the row is sent again next time -> consumers must be idempotent.
 *
 * Production notes (interview): with many instances use SELECT ... FOR UPDATE SKIP LOCKED so instances
 * don't publish the same rows, or use CDC (Debezium) to stream the outbox table to Kafka.
 */
@Component
public class OutboxPublisher {

	private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

	private final OutboxRepository outboxRepository;
	private final KafkaTemplate<String, String> kafka;

	public OutboxPublisher(OutboxRepository outboxRepository, KafkaTemplate<String, String> kafka) {
		this.outboxRepository = outboxRepository;
		this.kafka = kafka;
	}

	@Scheduled(fixedDelayString = "${outbox.poll-ms:500}")
	@Transactional
	public void publishPending() {
		for (OutboxEvent e : outboxRepository.findTop100BySentAtIsNullOrderByIdAsc()) {
			try {
				// .get() waits for the broker ACK (acks=all) -> we only mark sent when Kafka really has it
				kafka.send(e.getTopic(), e.getMsgKey(), e.getPayload()).get(5, TimeUnit.SECONDS);
				e.markSent();
			} catch (InterruptedException ie) {
				Thread.currentThread().interrupt();
				return;
			} catch (Exception ex) {
				// Kafka down: stop here (keep ordering), retry on next tick
				log.warn("Outbox publish failed for id={}, will retry: {}", e.getId(), ex.getMessage());
				return;
			}
		}
	}
}
