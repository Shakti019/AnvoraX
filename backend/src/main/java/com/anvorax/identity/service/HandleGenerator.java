package com.anvorax.identity.service;

import com.anvorax.identity.repository.AnonymousIdentityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.List;

/**
 * Produces pseudonyms that are memorable but carry no trace of the real
 * account — no derivation from username or email, so a handle can never be
 * reversed offline.
 */
@Component
@RequiredArgsConstructor
public class HandleGenerator {

	private static final List<String> ADJECTIVES = List.of(
			"shadow", "quiet", "hidden", "silent", "veiled", "masked", "amber", "cobalt",
			"drifting", "midnight", "crimson", "hollow", "ember", "frost", "lunar", "nomad");

	private static final List<String> NOUNS = List.of(
			"fox", "raven", "wolf", "otter", "falcon", "moth", "heron", "lynx",
			"ibis", "koi", "wren", "orca", "vane", "quill", "pike", "sable");

	private static final int MAX_ATTEMPTS = 20;

	private final AnonymousIdentityRepository anonymousIdentityRepository;
	private final SecureRandom random = new SecureRandom();

	public String generateUniqueHandle() {
		for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
			String candidate = "%s_%s_%04d".formatted(
					ADJECTIVES.get(random.nextInt(ADJECTIVES.size())),
					NOUNS.get(random.nextInt(NOUNS.size())),
					random.nextInt(10_000));
			if (!anonymousIdentityRepository.existsByHandle(candidate)) {
				return candidate;
			}
		}
		// Astronomically unlikely; fall back to a collision-proof suffix.
		return "anon_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
	}

	public String generateAvatarSeed() {
		byte[] seed = new byte[12];
		random.nextBytes(seed);
		return java.util.HexFormat.of().formatHex(seed);
	}
}
