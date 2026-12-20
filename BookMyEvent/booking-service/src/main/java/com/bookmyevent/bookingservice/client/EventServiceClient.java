package com.bookmyevent.bookingservice.client;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.bookmyevent.bookingservice.dto.Dtos.CheckoutResponse;
import com.bookmyevent.bookingservice.exception.DownstreamException;

/**
 * SYNCHRONOUS call to event-service (REST). Used only where we need an answer RIGHT NOW:
 * "Are these seats really held by this user, and what do they cost?"
 * (Never trust the price sent by the client!)
 *
 * Timeouts are mandatory: without them a slow event-service would block our threads forever
 * and take booking-service down too (cascading failure).
 */
@Component
public class EventServiceClient {

	private final RestClient rest;

	public EventServiceClient(@Value("${event-service.url:http://localhost:8082}") String baseUrl) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(2000);
		factory.setReadTimeout(3000);
		this.rest = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
	}

	/** Verifies the hold belongs to the caller and extends it for the payment window. */
	public CheckoutResponse checkout(Long showId, List<String> seatNumbers, String authorizationHeader) {
		try {
			return rest.post()
					.uri("/api/v1/shows/{showId}/holds/checkout", showId)
					.header(HttpHeaders.AUTHORIZATION, authorizationHeader) // forward the user's JWT
					.contentType(MediaType.APPLICATION_JSON)
					.body(Map.of("seatNumbers", seatNumbers))
					.retrieve()
					.body(CheckoutResponse.class);
		} catch (HttpClientErrorException e) {
			// 404 show not found, 409 seats not held -> pass the same status back to the client
			throw new DownstreamException(e.getStatusCode().value(), e.getResponseBodyAsString());
		} catch (ResourceAccessException | HttpServerErrorException e) {
			// timeout / connection refused / 5xx -> 503 Service Unavailable
			throw new DownstreamException(503, "{\"message\":\"event-service unavailable, try again\"}");
		}
	}
}
