package com.anvorax.common.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Transport-friendly page wrapper — avoids leaking Spring's {@code Page}
 * serialization shape, which is unstable across versions.
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages, boolean last) {

	public static <T> PageResponse<T> from(Page<T> page) {
		return new PageResponse<>(
				page.getContent(),
				page.getNumber(),
				page.getSize(),
				page.getTotalElements(),
				page.getTotalPages(),
				page.isLast());
	}
}
