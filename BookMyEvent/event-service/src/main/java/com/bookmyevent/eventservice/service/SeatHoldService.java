package com.bookmyevent.eventservice.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bookmyevent.eventservice.dto.HoldResponse;
import com.bookmyevent.eventservice.entity.Seat;
import com.bookmyevent.eventservice.entity.SeatStatus;
import com.bookmyevent.eventservice.entity.Show;
import com.bookmyevent.eventservice.exception.InvalidRequestException;
import com.bookmyevent.eventservice.exception.SeatUnavailableException;
import com.bookmyevent.eventservice.repository.SeatRepository;

/**
 * Seat holding = the "2 users, 1 seat" problem.
 *
 * Strategy (layer 1 of 2 - DB level):
 *  - All-or-nothing: hold ALL requested seats or NONE (inside one @Transactional).
 *  - Optimistic locking (@Version on Seat): if two users race for the same seat,
 *    the second commit fails with OptimisticLockException -> mapped to 409.
 *  - Hold has a TTL (default 5 min). Unpaid holds expire and seats return to the pool.
 *
 * Layer 2 (next step) = Redis distributed lock, to reject the loser BEFORE it touches the DB.
 */
@Service
public class SeatHoldService {

	private final SeatRepository seatRepository;
	private final ShowService showService;
	private final long holdMinutes;
	private final long paymentWindowMinutes;

	public SeatHoldService(SeatRepository seatRepository, ShowService showService,
	                       @Value("${booking.hold-minutes:5}") long holdMinutes,
	                       @Value("${booking.payment-window-minutes:10}") long paymentWindowMinutes) {
		this.seatRepository = seatRepository;
		this.showService = showService;
		this.holdMinutes = holdMinutes;
		this.paymentWindowMinutes = paymentWindowMinutes;
	}

	@Transactional
	public HoldResponse hold(Long showId, List<String> seatNumbers, Long userId) {
		Show show = showService.findShow(showId);

		// Duplicates in request like ["A1","A1"] -> reject
		Set<String> unique = new HashSet<>(seatNumbers);
		if (unique.size() != seatNumbers.size()) {
			throw new InvalidRequestException("Duplicate seat numbers in request");
		}

		List<Seat> seats = seatRepository.findByShow_IdAndSeatNumberIn(showId, seatNumbers);
		if (seats.size() != seatNumbers.size()) {
			throw new InvalidRequestException("One or more seats do not exist for this show");
		}

		LocalDateTime now = LocalDateTime.now();
		List<String> taken = seats.stream()
				.filter(s -> !s.isAvailableAt(now))
				.map(Seat::getSeatNumber)
				.toList();
		if (!taken.isEmpty()) {
			// Nothing was modified yet -> nothing to roll back
			throw new SeatUnavailableException("Seats not available: " + taken);
		}

		LocalDateTime expiresAt = now.plusMinutes(holdMinutes);
		BigDecimal total = BigDecimal.ZERO;
		for (Seat seat : seats) {
			seat.hold(userId, expiresAt); // dirty checking -> UPDATE ... WHERE id=? AND version=?
			total = total.add(show.priceFor(seat.getCategory()));
		}

		// flush() sends the UPDATEs NOW (not at commit), so a version conflict is thrown inside this method
		seatRepository.flush();

		return new HoldResponse(showId, seats.stream().map(Seat::getSeatNumber).sorted().toList(), total, expiresAt);
	}

	/** User cancels: release only seats THEY hold (can't release someone else's). Also used as saga compensation. */
	@Transactional
	public void release(Long showId, List<String> seatNumbers, Long userId) {
		List<Seat> seats = seatRepository.findByShow_IdAndSeatNumberIn(showId, seatNumbers);
		for (Seat seat : seats) {
			if (seat.getStatus() == SeatStatus.HELD && userId.equals(seat.getHeldByUserId())) {
				seat.release();
			}
		}
	}

	/**
	 * Called by booking-service (REST) right before payment.
	 * Verifies every seat is HELD by this user and not expired, computes the REAL price server-side,
	 * and extends the hold so it can't expire while the payment is in progress.
	 */
	@Transactional
	public HoldResponse checkout(Long showId, List<String> seatNumbers, Long userId) {
		Show show = showService.findShow(showId);
		List<Seat> seats = seatRepository.findByShow_IdAndSeatNumberIn(showId, seatNumbers);
		LocalDateTime now = LocalDateTime.now();

		List<String> notHeld = seats.stream()
				.filter(s -> s.getStatus() != SeatStatus.HELD || !userId.equals(s.getHeldByUserId())
						|| s.getHoldExpiresAt().isBefore(now))
				.map(Seat::getSeatNumber).toList();
		if (seats.size() != seatNumbers.size() || !notHeld.isEmpty()) {
			throw new SeatUnavailableException("Seats are not held by you (or hold expired): "
					+ (notHeld.isEmpty() ? seatNumbers : notHeld));
		}

		LocalDateTime expiresAt = now.plusMinutes(paymentWindowMinutes);
		BigDecimal total = BigDecimal.ZERO;
		for (Seat seat : seats) {
			seat.hold(userId, expiresAt);
			total = total.add(show.priceFor(seat.getCategory()));
		}
		return new HoldResponse(showId, seats.stream().map(Seat::getSeatNumber).sorted().toList(), total, expiresAt);
	}

	/**
	 * Saga step: payment succeeded -> HELD seats become BOOKED (permanent).
	 * IDEMPOTENT: if the event is redelivered, seats are already BOOKED and nothing changes.
	 */
	@Transactional
	public int confirmBooking(Long showId, List<String> seatNumbers, Long userId) {
		int changed = 0;
		for (Seat seat : seatRepository.findByShow_IdAndSeatNumberIn(showId, seatNumbers)) {
			if (seat.getStatus() == SeatStatus.HELD && userId.equals(seat.getHeldByUserId())) {
				seat.book();
				changed++;
			}
		}
		return changed;
	}
}
