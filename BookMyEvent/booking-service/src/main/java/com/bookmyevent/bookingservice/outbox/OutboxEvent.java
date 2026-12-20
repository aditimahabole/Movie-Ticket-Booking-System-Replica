package com.bookmyevent.bookingservice.outbox;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * TRANSACTIONAL OUTBOX row.
 *
 * Problem ("dual write"): save booking to DB, then send to Kafka. If the app crashes in between,
 * the DB says "booking exists" but payment never hears about it (or the reverse).
 *
 * Fix: write the message into this table IN THE SAME DB TRANSACTION as the booking.
 * Either both are saved or neither. A background publisher then ships unsent rows to Kafka.
 */
@Entity
@Table(name = "outbox_events", indexes = @Index(name = "idx_outbox_unsent", columnList = "sentAt, id"))
public class OutboxEvent {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String topic;

	@Column(nullable = false)
	private String msgKey;

	@Column(nullable = false, length = 4000)
	private String payload;

	@Column(nullable = false)
	private LocalDateTime createdAt = LocalDateTime.now();

	private LocalDateTime sentAt;

	protected OutboxEvent() {
	}

	public OutboxEvent(String topic, String msgKey, String payload) {
		this.topic = topic;
		this.msgKey = msgKey;
		this.payload = payload;
	}

	public void markSent() {
		this.sentAt = LocalDateTime.now();
	}

	public Long getId() { return id; }
	public String getTopic() { return topic; }
	public String getMsgKey() { return msgKey; }
	public String getPayload() { return payload; }
	public LocalDateTime getSentAt() { return sentAt; }
}
