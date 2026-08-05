package com.anvorax.auth.service;

import com.anvorax.auth.dto.AuthResponse;
import com.anvorax.auth.dto.LoginRequest;
import com.anvorax.auth.dto.MeResponse;
import com.anvorax.auth.dto.RegisterRequest;
import com.anvorax.auth.entity.RefreshToken;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.exception.DuplicateResourceException;
import com.anvorax.common.service.AuditService;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.identity.service.IdentityTokenService;
import com.anvorax.security.RoleName;
import com.anvorax.user.entity.Role;
import com.anvorax.user.entity.User;
import com.anvorax.user.mapper.UserMapper;
import com.anvorax.user.repository.RoleRepository;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final RefreshTokenService refreshTokenService;
	private final IdentityTokenService identityTokenService;
	private final PasswordEncoder passwordEncoder;
	private final UserMapper userMapper;
	private final AuditService auditService;

	@Transactional
	public AuthResponse register(RegisterRequest request, String deviceInfo) {
		if (userRepository.existsByEmailIgnoreCase(request.email())) {
			throw new DuplicateResourceException("An account with this email already exists");
		}
		if (userRepository.existsByUsernameIgnoreCase(request.username())) {
			throw new DuplicateResourceException("This username is taken");
		}

		Role defaultRole = roleRepository.findByName(RoleName.ROLE_USER)
				.orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_USER)));

		User user = User.builder()
				.email(request.email().toLowerCase())
				.username(request.username())
				.passwordHash(passwordEncoder.encode(request.password()))
				.displayName(request.displayName() == null || request.displayName().isBlank()
						? request.username()
						: request.displayName())
				.build();
		user.addRole(defaultRole);
		User saved = userRepository.save(user);

		auditService.record(saved.getId(), "USER_REGISTERED", "User", saved.getId().toString(), null);
		return issueSession(saved, deviceInfo);
	}

	@Transactional
	public AuthResponse login(LoginRequest request, String deviceInfo) {
		User user = userRepository.findByEmailIgnoreCase(request.email())
				.orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

		if (user.getPasswordHash() == null) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "OAUTH_ACCOUNT",
					"This account signs in with " + user.getAuthProvider());
		}
		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new BadCredentialsException("Invalid email or password");
		}
		if (!user.isActive()) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_ACTIVE",
					"This account is " + user.getStatus());
		}

		auditService.record(user.getId(), "USER_LOGIN", "User", user.getId().toString(), null);
		return issueSession(user, deviceInfo);
	}

	/**
	 * Rotates the refresh token on every use: the presented token is revoked and
	 * a fresh one issued, so a stolen token is usable at most once before the
	 * legitimate client's next refresh invalidates it.
	 */
	@Transactional
	public AuthResponse refresh(String rawRefreshToken, String deviceInfo) {
		RefreshToken existing = refreshTokenService.requireUsable(rawRefreshToken);
		User user = existing.getUser();
		if (!user.isActive()) {
			throw new BusinessException(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_ACTIVE",
					"This account is " + user.getStatus());
		}
		refreshTokenService.revoke(rawRefreshToken);
		return issueSession(user, deviceInfo);
	}

	@Transactional
	public void logout(String rawRefreshToken) {
		refreshTokenService.revoke(rawRefreshToken);
	}

	@Transactional(readOnly = true)
	public MeResponse describe(User user, IdentityContext identity) {
		List<String> roles = user.getRoles().stream().map(role -> role.getName().name()).toList();
		if (identity.isAnonymous()) {
			// Real account details are withheld even from the account's own owner
			// here, so this response is safe to reuse wherever content is rendered.
			return new MeResponse(identity.anonymousIdentityId(), IdentityMode.ANONYMOUS, identity.displayHandle(),
					identity.displayHandle(), null, null, null, roles);
		}
		return new MeResponse(user.getId(), IdentityMode.PUBLIC, user.getUsername(), user.getDisplayName(),
				user.getAvatarUrl(), user.getEmail(), user.getUsername(), roles);
	}

	private AuthResponse issueSession(User user, String deviceInfo) {
		var accessToken = identityTokenService.issueFor(user, IdentityMode.PUBLIC);
		String refreshToken = refreshTokenService.issue(user, deviceInfo);
		return AuthResponse.of(accessToken.token(), refreshToken, accessToken.expiresIn(), IdentityMode.PUBLIC,
				userMapper.toUserResponse(user));
	}
}
