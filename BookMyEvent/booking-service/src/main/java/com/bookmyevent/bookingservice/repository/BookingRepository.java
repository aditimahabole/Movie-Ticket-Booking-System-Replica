package com.bookmyevent.bookingservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bookmyevent.bookingservice.entity.Booking;

public interface BookingRepository extends JpaRepository<Booking, Long> {

	Optional<Booking> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

	Optional<Booking> findByIdAndUserId(Long id, Long userId);

	List<Booking> findByUserIdOrderByIdDesc(Long userId);
}
