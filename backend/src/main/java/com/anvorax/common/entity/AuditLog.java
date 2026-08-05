package com.anvorax.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/**
 * Append-only trail of security-relevant actions. Every de-anonymisation
 * (resolving an anonymous identity back to its real user) must land here —
 * that is what makes the Dual Identity System accountable rather than opaque.
 */
@Entity
@Table(name = "audit_logs", indexes = {
		@Index(name = "idx_audit_actor", columnList = "actor_user_id"),
		@Index(name = "idx_audit_action", columnList = "action")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog extends BaseEntity {

	@Column(name = "actor_user_id")
	private UUID actorUserId;

	@Column(nullable = false, length = 100)
	private String action;

	@Column(name = "target_type", length = 100)
	private String targetType;

	@Column(name = "target_id", length = 100)
	private String targetId;

	@Column(name = "ip_address", length = 64)
	private String ipAddress;

	@Column(name = "user_agent", length = 512)
	private String userAgent;

	@Column(length = 1000)
	private String detail;
}
