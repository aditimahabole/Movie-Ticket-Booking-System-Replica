package com.bookmyevent.eventservice.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

// Max 10 seats per request: stops one user from grabbing a whole show (fairness / abuse protection)
public record HoldRequest(@NotEmpty @Size(max = 10) List<String> seatNumbers) {
}
