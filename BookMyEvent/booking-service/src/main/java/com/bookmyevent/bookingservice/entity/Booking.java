package com.bookmyevent.bookingservice.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

/**
 * Booking lives in booking-service's OWN database (bookingdb).
 * It stores showId/userId as plain IDs - no foreign keys across services (database-per-service).
 */
@Entity
@Table(name = "bookings",
		// IDEMPOTENCY at DB level: one booking per (user, Idempotency-Key)
		uniqueConstraints = @UniqueConstraint(name = "uk_booking_user_idem", columnNames = {"userId", "idempotencyKey"}),
		indexes = @Index(name = "idx_booking_user", columnList = "userId"))
public class Booking {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private Long showId;

	@Column(nullable = false)
	private String seatNumbers; // "A1,A2" - simple; a child table would be more normalized

	@Column(nullable = false, precision = 10, scale = 2)
	private BigDecimal amount;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private BookingStatus status = BookingStatus.PENDING_PAYMENT;

	@Column(nullable = false, length = 100)
	private String idempotencyKey;

	private String paymentId;
	private String failureReason;

	@Column(nullable = false, updatable = false)
	private LocalDateTime createdAt = LocalDateTime.now();

	private LocalDateTime updatedAt;

	@Version
	private Long version;

	protected Booking() {
	}

	public Booking(Long userId, Long showId, List<String> seats, BigDecimal amount, String idempotencyKey) {
		this.userId = userId;
		this.showId = showId;
		this.seatNumbers = String.join(",", seats);
		this.amount = amount;
		this.idempotencyKey = idempotencyKey;
	}

	@PreUpdate
	void onUpdate() {
		this.updatedAt = LocalDateTime.now();
	}

	public void confirm(String paymentId) {
		this.status = BookingStatus.CONFIRMED;
		this.paymentId = paymentId;
	}

	public void fail(String reason) {
		this.status = BookingStatus.FAILED;
		this.failureReason = reason;
	}

	public List<String> getSeatList() {
		return Arrays.asList(seatNumbers.split(","));
	}

	public Long getId() { return id; }
	public Long getUserId() { return userId; }
	public Long getShowId() { return showId; }
	public BigDecimal getAmount() { return amount; }
	public BookingStatus getStatus() { return status; }
	public String getPaymentId() { return paymentId; }
	public String getFailureReason() { return failureReason; }
	public LocalDateTime getCreatedAt() { return createdAt; }
	public LocalDateTime getUpdatedAt() { return updatedAt; }
}
