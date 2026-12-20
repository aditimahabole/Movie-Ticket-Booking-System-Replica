package com.bookmyevent.bookingservice.exception;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import tools.jackson.databind.json.JsonMapper;

@RestControllerAdvice
public class GlobalExceptionHandler {

	public record ErrorResponse(int status, String error, String message, LocalDateTime timestamp) {}

	private final JsonMapper json;

	public GlobalExceptionHandler(JsonMapper json) {
		this.json = json;
	}

	private ResponseEntity<ErrorResponse> build(HttpStatus status, String message) {
		return ResponseEntity.status(status)
				.body(new ErrorResponse(status.value(), status.getReasonPhrase(), message, LocalDateTime.now()));
	}

	@ExceptionHandler(BookingNotFoundException.class)
	public ResponseEntity<ErrorResponse> notFound(BookingNotFoundException ex) {
		return build(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@ExceptionHandler(DownstreamException.class)
	public ResponseEntity<ErrorResponse> downstream(DownstreamException ex) {
		String message = "Request rejected by event-service";
		try {
			Object m = json.readValue(ex.getBody(), Map.class).get("message");
			if (m != null) {
				message = m.toString();
			}
		} catch (RuntimeException ignored) {
			// body was not JSON; keep generic message
		}
		return build(HttpStatus.valueOf(ex.getStatus()), message);
	}

	@ExceptionHandler(MissingRequestHeaderException.class)
	public ResponseEntity<ErrorResponse> missingHeader(MissingRequestHeaderException ex) {
		return build(HttpStatus.BAD_REQUEST, "Missing required header: " + ex.getHeaderName());
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ErrorResponse> badArgument(IllegalArgumentException ex) {
		return build(HttpStatus.BAD_REQUEST, ex.getMessage());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException ex) {
		Map<String, String> errors = new HashMap<>();
		ex.getBindingResult().getFieldErrors().forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));
		return ResponseEntity.badRequest().body(errors);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ErrorResponse> generic(Exception ex) {
		return build(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong");
	}
}
