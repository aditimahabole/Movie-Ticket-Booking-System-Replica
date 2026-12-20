package com.bookmyevent.eventservice.entity;

// Seat lifecycle (state machine):
// AVAILABLE --hold--> HELD --confirm--> BOOKED
//     ^                 |
//     +----release------+   (user cancels or hold expires)
public enum SeatStatus {
	AVAILABLE, HELD, BOOKED
}
