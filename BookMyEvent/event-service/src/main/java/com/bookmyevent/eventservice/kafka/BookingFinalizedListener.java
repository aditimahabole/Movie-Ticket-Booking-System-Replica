package com.bookmyevent.eventservice.kafka;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.bookmyevent.eventservice.service.SeatHoldService;

import tools.jackson.databind.json.JsonMapper;

/**
 * Last step of the booking saga, inside event-service:
 *   CONFIRMED -> seats HELD -> BOOKED
 *   FAILED    -> seats HELD -> AVAILABLE  (COMPENSATING ACTION: undo the hold)
 */
@Component
public class BookingFinalizedListener {

	private static final Logger log = LoggerFactory.getLogger(BookingFinalizedListener.class);

	public record BookingFinalizedEvent(Long bookingId, Long showId, Long userId, List<String> seatNumbers, String status) {
	}

	private final SeatHoldService seatHoldService;
	private final JsonMapper json;

	public BookingFinalizedListener(SeatHoldService seatHoldService, JsonMapper json) {
		this.seatHoldService = seatHoldService;
		this.json = json;
	}

	@KafkaListener(topics = "booking.finalized", groupId = "event-service")
	public void onBookingFinalized(String payload) {
		BookingFinalizedEvent e = json.readValue(payload, BookingFinalizedEvent.class);
		if ("CONFIRMED".equals(e.status())) {
			int n = seatHoldService.confirmBooking(e.showId(), e.seatNumbers(), e.userId());
			log.info("Booking {} confirmed: {} seats BOOKED", e.bookingId(), n);
		} else {
			seatHoldService.release(e.showId(), e.seatNumbers(), e.userId());
			log.info("Booking {} failed: seats {} released (compensation)", e.bookingId(), e.seatNumbers());
		}
	}
}
