package com.bookmyevent.bookingservice.entity;

//  PENDING_PAYMENT --payment ok-->     CONFIRMED
//  PENDING_PAYMENT --payment failed--> FAILED   (seats released = compensation)
public enum BookingStatus {
	PENDING_PAYMENT, CONFIRMED, FAILED
}
