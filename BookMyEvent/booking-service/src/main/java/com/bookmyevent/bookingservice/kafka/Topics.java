package com.bookmyevent.bookingservice.kafka;

/**
 * Kafka topic names = the CONTRACT between services.
 *
 *  booking.created   booking-service -> payment-service   key = bookingId
 *  payment.result    payment-service -> booking-service   key = bookingId
 *  booking.finalized booking-service -> event-service     key = showId
 *
 * Message KEY decides the partition: same key -> same partition -> processed IN ORDER.
 */
public final class Topics {
	public static final String BOOKING_CREATED = "booking.created";
	public static final String PAYMENT_RESULT = "payment.result";
	public static final String BOOKING_FINALIZED = "booking.finalized";

	private Topics() {
	}
}
