package com.anvorax.user.entity;

import com.anvorax.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

/**
 * The real, accountable account. Never exposed on anonymous surfaces — see
 * {@code com.anvorax.identity.entity.AnonymousIdentity} for the alter ego.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

	@Column(nullable = false, unique = true, length = 320)
	private String email;

	@Column(nullable = false, unique = true, length = 30)
	private String username;

	/** Null for OAuth2-only accounts. */
	@Column(name = "password_hash", length = 100)
	private String passwordHash;

	@Column(name = "display_name", length = 80)
	private String displayName;

	@Column(name = "avatar_url", length = 512)
	private String avatarUrl;

	@Column(length = 500)
	private String bio;

	@Column(name = "email_verified", nullable = false)
	@Builder.Default
	private boolean emailVerified = false;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	@Builder.Default
	private UserStatus status = UserStatus.ACTIVE;

	@Enumerated(EnumType.STRING)
	@Column(name = "auth_provider", nullable = false, length = 20)
	@Builder.Default
	private AuthProvider authProvider = AuthProvider.LOCAL;

	@Column(name = "provider_id", length = 128)
	private String providerId;

	@ManyToMany(fetch = FetchType.EAGER)
	@JoinTable(name = "user_roles",
			joinColumns = @JoinColumn(name = "user_id"),
			inverseJoinColumns = @JoinColumn(name = "role_id"))
	@Builder.Default
	private Set<Role> roles = new HashSet<>();

	public void addRole(Role role) {
		roles.add(role);
	}

	public boolean isActive() {
		return status == UserStatus.ACTIVE;
	}
}
