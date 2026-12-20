package com.bookmyevent.eventservice.service;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.bookmyevent.eventservice.repository.SeatRepository;

/**
 * Background job: every 60s, flip expired HELD seats back to AVAILABLE with ONE bulk UPDATE.
 * (Reads already treat expired holds as available - this just keeps the DB tidy.)
 *
 * Caveat for interviews: with 3 instances running, all 3 run this job. Harmless here (idempotent UPDATE),
 * but for non-idempotent jobs you'd use a distributed lock (ShedLock / Redis) so only one instance runs it.
 */
@Component
public class HoldExpiryJob {

	private static final Logger log = LoggerFactory.getLogger(HoldExpiryJob.class);
	private final SeatRepository seatRepository;

	public HoldExpiryJob(SeatRepository seatRepository) {
		this.seatRepository = seatRepository;
	}

	@Scheduled(fixedDelayString = "${booking.expiry-job-ms:60000}")
	@Transactional
	public void releaseExpiredHolds() {
		int released = seatRepository.releaseExpiredHolds(LocalDateTime.now());
		if (released > 0) {
			log.info("Released {} expired seat holds", released);
		}
	}
}
