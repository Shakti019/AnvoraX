package com.anvorax.auth.repository;

import com.anvorax.auth.entity.RefreshToken;
import com.anvorax.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	@Modifying
	@Query("update RefreshToken t set t.revoked = true where t.user = :user and t.revoked = false")
	int revokeAllForUser(@Param("user") User user);
}
