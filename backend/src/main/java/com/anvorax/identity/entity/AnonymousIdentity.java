package com.anvorax.identity.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The anonymous alter ego of a {@link User}.
 *
 * <p>This row <em>is</em> the secure identity mapping at the heart of the Dual
 * Identity System: public surfaces only ever render {@link #handle}, while the
 * {@code user} foreign key lets moderation and admin resolve an anonymous actor
 * back to a real, accountable account. Every such resolution must be written to
 * the audit trail.
 */
@Entity
@Table(name = "anonymous_identities")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnonymousIdentity extends BaseEntity {

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, unique = true)
	private User user;

	/** Public-facing pseudonym, e.g. {@code shadow_4821}. */
	@Column(nullable = false, unique = true, length = 40)
	private String handle;

	/** Deterministic seed for a generated avatar, so the alias looks stable. */
	@Column(name = "avatar_seed", length = 64)
	private String avatarSeed;

	@Column(nullable = false)
	@Builder.Default
	private boolean active = true;
}
