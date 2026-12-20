package com.bookmyevent.bookingservice.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.bookmyevent.bookingservice.client.EventServiceClient;
import com.bookmyevent.bookingservice.dto.Dtos.BookingResponse;
import com.bookmyevent.bookingservice.dto.Dtos.CheckoutResponse;
import com.bookmyevent.bookingservice.dto.Dtos.CreateBookingRequest;
import com.bookmyevent.bookingservice.entity.Booking;
import com.bookmyevent.bookingservice.entity.BookingStatus;
import com.bookmyevent.bookingservice.exception.BookingNotFoundException;
import com.bookmyevent.bookingservice.kafka.Events.BookingCreatedEvent;
import com.bookmyevent.bookingservice.kafka.Events.BookingFinalizedEvent;
import com.bookmyevent.bookingservice.kafka.Events.PaymentResultEvent;
import com.bookmyevent.bookingservice.kafka.Topics;
import com.bookmyevent.bookingservice.outbox.OutboxEvent;
import com.bookmyevent.bookingservice.outbox.OutboxRepository;
import com.bookmyevent.bookingservice.repository.BookingRepository;
import com.bookmyevent.bookingservice.security.AuthUser;

import tools.jackson.databind.json.JsonMapper;

/**
 * BOOKING SAGA (choreography - each service reacts to events, no central coordinator):
 *
 *  1. POST /bookings  -> verify hold (REST to event-service) -> save Booking(PENDING) + outbox(BookingCreated)
 *  2. payment-service consumes BookingCreated -> charges -> publishes PaymentResult
 *  3. booking-service consumes PaymentResult -> CONFIRMED / FAILED + outbox(BookingFinalized)
 *  4. event-service consumes BookingFinalized -> seats BOOKED, or RELEASED (= compensating action)
 *
 * No distributed transaction (2PC) across services: each step is a LOCAL transaction,
 * and failures are undone by compensating actions -> eventual consistency.
 */
@Service
public class BookingService {

	private static final Logger log = LoggerFactory.getLogger(BookingService.class);

	private final BookingRepository bookingRepository;
	private final OutboxRepository outboxRepository;
	private final EventServiceClient eventServiceClient;
	private final TransactionTemplate tx;
	private final JsonMapper json;

	public BookingService(BookingRepository bookingRepository, OutboxRepository outboxRepository,
	                      EventServiceClient eventServiceClient, TransactionTemplate tx, JsonMapper json) {
		this.bookingRepository = bookingRepository;
		this.outboxRepository = outboxRepository;
		this.eventServiceClient = eventServiceClient;
		this.tx = tx;
		this.json = json;
	}

	/**
	 * IDEMPOTENT create: the client sends an Idempotency-Key header (a UUID it generates once per "Pay" click).
	 * Retries / double clicks with the same key return the SAME booking instead of creating a second one.
	 *
	 * Not @Transactional on purpose: the REST call to event-service must NOT run inside a DB transaction
	 * (it would hold a DB connection while waiting on the network).
	 */
	public BookingResponse create(AuthUser user, String authHeader, String idempotencyKey, CreateBookingRequest req) {
		if (idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
			throw new IllegalArgumentException("Idempotency-Key must be 1-100 characters");
		}

		// 1. Fast path: already processed this key -> return the original result
		var existing = bookingRepository.findByUserIdAndIdempotencyKey(user.userId(), idempotencyKey);
		if (existing.isPresent()) {
			return toResponse(existing.get());
		}

		// 2. Ask event-service: are these seats held by THIS user? What's the real price? (extends the hold)
		CheckoutResponse checkout = eventServiceClient.checkout(req.showId(), req.seatNumbers(), authHeader);

		// 3. ONE local transaction: booking row + outbox row (no dual-write problem)
		try {
			return tx.execute(status -> {
				Booking booking = bookingRepository.save(new Booking(user.userId(), req.showId(),
						checkout.seatNumbers(), checkout.totalAmount(), idempotencyKey));
				addOutbox(Topics.BOOKING_CREATED, booking.getId(),
						new BookingCreatedEvent(booking.getId(), booking.getUserId(), booking.getShowId(), booking.getAmount()));
				return toResponse(booking);
			});
		} catch (DataIntegrityViolationException e) {
			// Race: two requests with the same key passed step 1 at the same time.
			// The unique constraint let only one insert win -> return the winner's booking.
			return bookingRepository.findByUserIdAndIdempotencyKey(user.userId(), idempotencyKey)
					.map(this::toResponse)
					.orElseThrow(() -> e);
		}
	}

	/**
	 * IDEMPOTENT consumer: Kafka may deliver the same message twice.
	 * We only act if the booking is still PENDING_PAYMENT; duplicates are ignored.
	 */
	@Transactional
	public void applyPaymentResult(PaymentResultEvent event) {
		Booking booking = bookingRepository.findById(event.bookingId()).orElse(null);
		if (booking == null) {
			log.warn("Payment result for unknown booking {}", event.bookingId());
			return;
		}
		if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
			log.info("Duplicate payment result for booking {} ignored (already {})", booking.getId(), booking.getStatus());
			return;
		}

		if (event.success()) {
			booking.confirm(event.paymentId());
		} else {
			booking.fail(event.reason());
		}

		// key = showId -> all finalizations of one show land on one partition, in order
		addOutbox(Topics.BOOKING_FINALIZED, booking.getShowId(), new BookingFinalizedEvent(booking.getId(),
				booking.getShowId(), booking.getUserId(), booking.getSeatList(), booking.getStatus().name()));
		log.info("Booking {} -> {}", booking.getId(), booking.getStatus());
	}

	@Transactional(readOnly = true)
	public BookingResponse getForUser(Long id, Long userId) {
		// Filter by userId too: users can't read other users' bookings (returns 404, not 403 -> doesn't leak existence)
		return bookingRepository.findByIdAndUserId(id, userId).map(this::toResponse)
				.orElseThrow(() -> new BookingNotFoundException(id));
	}

	@Transactional(readOnly = true)
	public List<BookingResponse> listForUser(Long userId) {
		return bookingRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::toResponse).toList();
	}

	private void addOutbox(String topic, Long key, Object event) {
		outboxRepository.save(new OutboxEvent(topic, String.valueOf(key), json.writeValueAsString(event)));
	}

	private BookingResponse toResponse(Booking b) {
		return new BookingResponse(b.getId(), b.getShowId(), b.getSeatList(), b.getAmount(), b.getStatus(),
				b.getPaymentId(), b.getFailureReason(), b.getCreatedAt());
	}
}
