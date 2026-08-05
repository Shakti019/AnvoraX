package com.anvorax.identity.repository;

import com.anvorax.identity.entity.AnonymousIdentity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AnonymousIdentityRepository extends JpaRepository<AnonymousIdentity, UUID> {

	Optional<AnonymousIdentity> findByUserId(UUID userId);

	Optional<AnonymousIdentity> findByHandle(String handle);

	boolean existsByHandle(String handle);
}
