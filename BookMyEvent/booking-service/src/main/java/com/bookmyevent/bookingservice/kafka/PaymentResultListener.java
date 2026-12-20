package com.bookmyevent.bookingservice.kafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.bookmyevent.bookingservice.kafka.Events.PaymentResultEvent;
import com.bookmyevent.bookingservice.service.BookingService;

import tools.jackson.databind.json.JsonMapper;

/**
 * Consumer: payment-service tells us if the payment succeeded.
 * groupId: all booking-service instances share one group -> each message handled by ONE instance.
 * Delivery is AT-LEAST-ONCE -> the handler must be idempotent (see BookingService.applyPaymentResult).
 */
@Component
public class PaymentResultListener {

	private final BookingService bookingService;
	private final JsonMapper json;

	public PaymentResultListener(BookingService bookingService, JsonMapper json) {
		this.bookingService = bookingService;
		this.json = json;
	}

	@KafkaListener(topics = Topics.PAYMENT_RESULT, groupId = "booking-service")
	public void onPaymentResult(String payload) {
		bookingService.applyPaymentResult(json.readValue(payload, PaymentResultEvent.class));
	}
}
