package com.anvorax.common.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Clamps client-supplied paging so no caller can ask for a million rows.
 */
public final class Pageables {

	private static final int MAX_SIZE = 100;

	private Pageables() {
	}

	public static Pageable of(int page, int size) {
		return PageRequest.of(Math.max(page, 0), clamp(size));
	}

	public static Pageable of(int page, int size, Sort sort) {
		return PageRequest.of(Math.max(page, 0), clamp(size), sort);
	}

	/** Keeps a caller's page window but imposes the server's own ordering. */
	public static Pageable resort(Pageable pageable, Sort sort) {
		return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
	}

	private static int clamp(int size) {
		return Math.min(Math.max(size, 1), MAX_SIZE);
	}
}
