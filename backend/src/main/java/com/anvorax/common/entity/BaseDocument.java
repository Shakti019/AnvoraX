package com.anvorax.common.entity;

import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;

import java.time.Instant;

/**
 * MongoDB counterpart to {@link BaseEntity}, used by the content modules
 * (video, shorts, post, comment, chat, story).
 */
@Getter
@Setter
public abstract class BaseDocument {

	@Id
	private String id;

	@CreatedDate
	private Instant createdAt;

	@LastModifiedDate
	private Instant updatedAt;
}
