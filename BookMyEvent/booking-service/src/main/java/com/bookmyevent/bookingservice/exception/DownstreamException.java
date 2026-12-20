package com.bookmyevent.bookingservice.exception;

// Error returned by another service; we forward its status code and message
public class DownstreamException extends RuntimeException {

	private final int status;
	private final String body;

	public DownstreamException(int status, String body) {
		super("Downstream error " + status);
		this.status = status;
		this.body = body;
	}

	public int getStatus() { return status; }
	public String getBody() { return body; }
}
