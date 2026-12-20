package com.bookmyevent.eventservice.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * One Event (e.g. "Dune 3") has many Shows (Fri 6pm, Fri 9pm, Sat 6pm...).
 * Each Show has its own seat inventory.
 */
@Entity
@Table(name = "shows", indexes = @Index(name = "idx_show_event", columnList = "event_id"))
public class Show {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Many shows -> one event. LAZY: don't load the Event unless we actually call getEvent().
	// (EAGER is the default for @ManyToOne and causes extra queries / N+1 problems.)
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "event_id", nullable = false)
	private Event event;

	@Column(nullable = false)
	private LocalDateTime startTime;

	@Column(nullable = false)
	private String screenName; // e.g. "Audi 3", "Main Stage"

	// BigDecimal for money: double has rounding errors (0.1 + 0.2 != 0.3)
	@Column(nullable = false, precision = 10, scale = 2)
	private BigDecimal silverPrice;

	@Column(nullable = false, precision = 10, scale = 2)
	private BigDecimal goldPrice;

	@Column(nullable = false, precision = 10, scale = 2)
	private BigDecimal platinumPrice;

	@Column(nullable = false)
	private Integer totalSeats;

	@Column(updatable = false)
	private LocalDateTime createdAt;

	@PrePersist
	protected void onCreate() {
		this.createdAt = LocalDateTime.now();
	}

	public Show() {
	}

	public BigDecimal priceFor(SeatCategory category) {
		return switch (category) {   // Java 17 switch expression
			case SILVER -> silverPrice;
			case GOLD -> goldPrice;
			case PLATINUM -> platinumPrice;
		};
	}

	public Long getId() { return id; }
	public Event getEvent() { return event; }
	public void setEvent(Event event) { this.event = event; }
	public LocalDateTime getStartTime() { return startTime; }
	public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
	public String getScreenName() { return screenName; }
	public void setScreenName(String screenName) { this.screenName = screenName; }
	public BigDecimal getSilverPrice() { return silverPrice; }
	public void setSilverPrice(BigDecimal silverPrice) { this.silverPrice = silverPrice; }
	public BigDecimal getGoldPrice() { return goldPrice; }
	public void setGoldPrice(BigDecimal goldPrice) { this.goldPrice = goldPrice; }
	public BigDecimal getPlatinumPrice() { return platinumPrice; }
	public void setPlatinumPrice(BigDecimal platinumPrice) { this.platinumPrice = platinumPrice; }
	public Integer getTotalSeats() { return totalSeats; }
	public void setTotalSeats(Integer totalSeats) { this.totalSeats = totalSeats; }
	public LocalDateTime getCreatedAt() { return createdAt; }
}
