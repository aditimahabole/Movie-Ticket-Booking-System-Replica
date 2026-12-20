package com.bookmyevent.userservice.exception;

public class InvalidCredentialsException extends RuntimeException {

	// Same message for "no such email" and "wrong password":
	// prevents attackers from discovering which emails are registered (user enumeration)
	public InvalidCredentialsException() {
		super("Invalid email or password");
	}
}
