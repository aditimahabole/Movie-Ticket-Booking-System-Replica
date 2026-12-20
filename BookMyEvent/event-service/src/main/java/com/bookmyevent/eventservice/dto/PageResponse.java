package com.bookmyevent.eventservice.dto;

import java.util.List;

import org.springframework.data.domain.Page;

// Our own stable JSON shape for paged results (Spring's Page JSON is internal and may change).
// Generic <T>: reusable for any type -> PageResponse<EventResponse>, PageResponse<ShowResponse>...
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages, boolean last) {

	public static <T> PageResponse<T> from(Page<T> p) {
		return new PageResponse<>(p.getContent(), p.getNumber(), p.getSize(),
				p.getTotalElements(), p.getTotalPages(), p.isLast());
	}
}
