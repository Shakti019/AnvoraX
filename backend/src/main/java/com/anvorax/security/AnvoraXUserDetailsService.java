package com.anvorax.security;

import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Loads principals for both login (by email) and token verification (by id).
 */
@Service
@RequiredArgsConstructor
public class AnvoraXUserDetailsService implements org.springframework.security.core.userdetails.UserDetailsService {

	private final UserRepository userRepository;

	@Override
	@Transactional(readOnly = true)
	public AnvoraXUserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
		return userRepository.findByEmailIgnoreCase(email)
				.map(AnvoraXUserDetails::new)
				.orElseThrow(() -> new UsernameNotFoundException("No account for " + email));
	}

	@Transactional(readOnly = true)
	public AnvoraXUserDetails loadById(UUID userId) {
		return userRepository.findById(userId)
				.map(AnvoraXUserDetails::new)
				.orElseThrow(() -> new UsernameNotFoundException("No account for id " + userId));
	}
}
