package com.bookmyevent.eventservice.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

/**
 * One row per seat per show. This is the table where double-booking must be prevented.
 */
@Entity
@Table(name = "seats",
		// DB guarantees a show can't have two "A5" seats
		uniqueConstraints = @UniqueConstraint(name = "uk_seat_show_number", columnNames = {"show_id", "seat_number"}),
		// Seat map query = WHERE show_id = ? -> index makes it fast
		indexes = @Index(name = "idx_seat_show_status", columnList = "show_id, status"))
public class Seat {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "show_id", nullable = false)
	private Show show;

	@Column(name = "seat_number", nullable = false)
	private String seatNumber; // "A1", "B12"

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private SeatCategory category;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private SeatStatus status = SeatStatus.AVAILABLE;

	// Who is holding / has booked it (userId from the JWT)
	private Long heldByUserId;

	// When the hold expires -> seat becomes available again
	private LocalDateTime holdExpiresAt;

	/**
	 * OPTIMISTIC LOCKING.
	 * Every UPDATE runs: ... SET version = version + 1 WHERE id = ? AND version = ?
	 * If two users read version 3 and both try to update, the first wins (version -> 4);
	 * the second matches 0 rows -> Hibernate throws OptimisticLockException -> we return 409.
	 * No DB locks are held while the user is thinking -> scales well.
	 */
	@Version
	private Long version;

	public Seat() {
	}

	public Seat(Show show, String seatNumber, SeatCategory category) {
		this.show = show;
		this.seatNumber = seatNumber;
		this.category = category;
	}

	/** A HELD seat whose hold has expired is effectively available again. */
	public boolean isAvailableAt(LocalDateTime now) {
		return status == SeatStatus.AVAILABLE
				|| (status == SeatStatus.HELD && holdExpiresAt != null && holdExpiresAt.isBefore(now));
	}

	public void hold(Long userId, LocalDateTime expiresAt) {
		this.status = SeatStatus.HELD;
		this.heldByUserId = userId;
		this.holdExpiresAt = expiresAt;
	}

	public void release() {
		this.status = SeatStatus.AVAILABLE;
		this.heldByUserId = null;
		this.holdExpiresAt = null;
	}

	public void book() {
		this.status = SeatStatus.BOOKED;
		this.holdExpiresAt = null;
	}

	public Long getId() { return id; }
	public Show getShow() { return show; }
	public String getSeatNumber() { return seatNumber; }
	public SeatCategory getCategory() { return category; }
	public SeatStatus getStatus() { return status; }
	public Long getHeldByUserId() { return heldByUserId; }
	public LocalDateTime getHoldExpiresAt() { return holdExpiresAt; }
	public Long getVersion() { return version; }
}
