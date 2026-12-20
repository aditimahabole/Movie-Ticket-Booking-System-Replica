package com.bookmyevent.eventservice.exception;

// 409 Conflict: the seat exists but someone else has it
public class SeatUnavailableException extends RuntimeException {
	public SeatUnavailableException(String message) {
		super(message);
	}
}
