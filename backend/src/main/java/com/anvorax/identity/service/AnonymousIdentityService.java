package com.anvorax.identity.service;

import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.common.service.AuditService;
import com.anvorax.identity.dto.AnonymousIdentityResponse;
import com.anvorax.identity.entity.AnonymousIdentity;
import com.anvorax.identity.repository.AnonymousIdentityRepository;
import com.anvorax.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Owns the secure mapping between a real account and its anonymous alter ego.
 */
@Service
@RequiredArgsConstructor
public class AnonymousIdentityService {

	private final AnonymousIdentityRepository anonymousIdentityRepository;
	private final HandleGenerator handleGenerator;
	private final AuditService auditService;

	/**
	 * Anonymous identities are created lazily — an account that never goes
	 * anonymous never gets a row, which keeps the mapping table small and its
	 * mere existence meaningful.
	 */
	@Transactional
	public AnonymousIdentity getOrCreateFor(User user) {
		return anonymousIdentityRepository.findByUserId(user.getId())
				.orElseGet(() -> {
					AnonymousIdentity identity = AnonymousIdentity.builder()
							.user(user)
							.handle(handleGenerator.generateUniqueHandle())
							.avatarSeed(handleGenerator.generateAvatarSeed())
							.active(true)
							.build();
					AnonymousIdentity saved = anonymousIdentityRepository.save(identity);
					auditService.record(user.getId(), "ANONYMOUS_IDENTITY_CREATED", "AnonymousIdentity",
							saved.getId().toString(), null);
					return saved;
				});
	}

	@Transactional(readOnly = true)
	public Optional<AnonymousIdentity> findFor(UUID userId) {
		return anonymousIdentityRepository.findByUserId(userId);
	}

	/**
	 * Resolves a pseudonym back to the real account. Restricted to moderation
	 * and admin, and always audited — this is the accountability half of the
	 * Dual Identity System.
	 */
	@Transactional
	public UUID resolveToUserId(UUID anonymousIdentityId, UUID requestedByUserId, String reason) {
		AnonymousIdentity identity = anonymousIdentityRepository.findById(anonymousIdentityId)
				.orElseThrow(() -> ResourceNotFoundException.of("AnonymousIdentity", anonymousIdentityId));
		auditService.record(requestedByUserId, "ANONYMOUS_IDENTITY_RESOLVED", "AnonymousIdentity",
				anonymousIdentityId.toString(), reason);
		return identity.getUser().getId();
	}

	public AnonymousIdentityResponse toResponse(AnonymousIdentity identity) {
		return new AnonymousIdentityResponse(identity.getId(), identity.getHandle(), identity.getAvatarSeed(),
				identity.isActive(), identity.getCreatedAt());
	}
}
