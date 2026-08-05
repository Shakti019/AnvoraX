package com.anvorax.security;

/**
 * Role-Based Access Control vocabulary. Values are stored verbatim in the
 * {@code roles} table and mapped straight onto Spring Security authorities,
 * so the {@code ROLE_} prefix is intentional.
 */
public enum RoleName {

	ROLE_USER,
	ROLE_CREATOR,
	ROLE_MODERATOR,
	ROLE_ADMIN
}
