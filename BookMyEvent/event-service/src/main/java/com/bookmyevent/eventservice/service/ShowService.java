package com.bookmyevent.eventservice.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bookmyevent.eventservice.dto.SeatResponse;
import com.bookmyevent.eventservice.dto.ShowRequest;
import com.bookmyevent.eventservice.dto.ShowResponse;
import com.bookmyevent.eventservice.entity.Event;
import com.bookmyevent.eventservice.entity.Seat;
import com.bookmyevent.eventservice.entity.SeatCategory;
import com.bookmyevent.eventservice.entity.Show;
import com.bookmyevent.eventservice.exception.EventNotFoundException;
import com.bookmyevent.eventservice.exception.InvalidRequestException;
import com.bookmyevent.eventservice.exception.ShowNotFoundException;
import com.bookmyevent.eventservice.repository.EventRepository;
import com.bookmyevent.eventservice.repository.SeatRepository;
import com.bookmyevent.eventservice.repository.ShowRepository;

@Service
public class ShowService {

	private final ShowRepository showRepository;
	private final SeatRepository seatRepository;
	private final EventRepository eventRepository;

	public ShowService(ShowRepository showRepository, SeatRepository seatRepository, EventRepository eventRepository) {
		this.showRepository = showRepository;
		this.seatRepository = seatRepository;
		this.eventRepository = eventRepository;
	}

	/**
	 * Creates the show AND its whole seat map in ONE transaction.
	 * If seat generation fails halfway, the show is rolled back too -> never a show with half its seats.
	 */
	@Transactional
	public ShowResponse create(Long eventId, ShowRequest req) {
		Event event = eventRepository.findById(eventId).orElseThrow(() -> new EventNotFoundException(eventId));

		ShowRequest.Layout layout = req.layout();
		if (layout.rows() > 26) {
			throw new InvalidRequestException("rows cannot exceed 26 (A-Z)");
		}
		if (layout.silverRows() + layout.goldRows() > layout.rows()) {
			throw new InvalidRequestException("silverRows + goldRows cannot exceed rows");
		}

		Show show = new Show();
		show.setEvent(event);
		show.setStartTime(req.startTime());
		show.setScreenName(req.screenName());
		show.setSilverPrice(req.pricing().silver());
		show.setGoldPrice(req.pricing().gold());
		show.setPlatinumPrice(req.pricing().platinum());
		show.setTotalSeats(layout.rows() * layout.seatsPerRow());
		show = showRepository.save(show);

		// Generate seats: row 0 -> 'A', row 1 -> 'B' ... ('A' + r) is char arithmetic
		List<Seat> seats = new ArrayList<>();
		for (int r = 0; r < layout.rows(); r++) {
			char rowLetter = (char) ('A' + r);
			SeatCategory category = r < layout.silverRows() ? SeatCategory.SILVER
					: r < layout.silverRows() + layout.goldRows() ? SeatCategory.GOLD
					: SeatCategory.PLATINUM;
			for (int n = 1; n <= layout.seatsPerRow(); n++) {
				seats.add(new Seat(show, rowLetter + String.valueOf(n), category));
			}
		}
		// saveAll = one call instead of N separate save() calls
		seatRepository.saveAll(seats);

		return toResponse(show, seats.size());
	}

	@Transactional(readOnly = true)
	public List<ShowResponse> listForEvent(Long eventId) {
		if (!eventRepository.existsById(eventId)) {
			throw new EventNotFoundException(eventId);
		}
		return showRepository.findByEvent_IdOrderByStartTimeAsc(eventId).stream()
				.map(s -> toResponse(s, countAvailable(s.getId())))
				.toList();
	}

	@Transactional(readOnly = true)
	public ShowResponse getById(Long showId) {
		Show show = findShow(showId);
		return toResponse(show, countAvailable(showId));
	}

	/** Seat map for the UI. Expired holds are shown as AVAILABLE. */
	@Transactional(readOnly = true)
	public List<SeatResponse> seatMap(Long showId) {
		Show show = findShow(showId);
		var now = java.time.LocalDateTime.now();
		return seatRepository.findByShow_IdOrderBySeatNumberAsc(showId).stream()
				// DB sorts text: "A10" < "A2". Sort naturally: by row letter, then by seat number as int.
				.sorted(java.util.Comparator
						.comparing((Seat s) -> s.getSeatNumber().charAt(0))
						.thenComparingInt(s -> Integer.parseInt(s.getSeatNumber().substring(1))))
				.map(seat -> new SeatResponse(
						seat.getSeatNumber(),
						seat.getCategory(),
						seat.isAvailableAt(now) ? com.bookmyevent.eventservice.entity.SeatStatus.AVAILABLE : seat.getStatus(),
						show.priceFor(seat.getCategory())))
				.toList();
	}

	// ---------- helpers ----------

	Show findShow(Long showId) {
		return showRepository.findById(showId).orElseThrow(() -> new ShowNotFoundException(showId));
	}

	private long countAvailable(Long showId) {
		var now = java.time.LocalDateTime.now();
		return seatRepository.findByShow_IdOrderBySeatNumberAsc(showId).stream()
				.filter(seat -> seat.isAvailableAt(now))
				.count();
	}

	private ShowResponse toResponse(Show s, long available) {
		return new ShowResponse(s.getId(), s.getEvent().getId(), s.getStartTime(), s.getScreenName(),
				s.getSilverPrice(), s.getGoldPrice(), s.getPlatinumPrice(), s.getTotalSeats(), available);
	}
}
