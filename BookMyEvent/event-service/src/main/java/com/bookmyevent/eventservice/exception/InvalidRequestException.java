package com.bookmyevent.eventservice.exception;

// 400 Bad Request: input is syntactically valid but violates a business rule
public class InvalidRequestException extends RuntimeException {
	public InvalidRequestException(String message) {
		super(message);
	}
}
