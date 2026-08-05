package com.anvorax.user.service;

import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.user.dto.PublicUserResponse;
import com.anvorax.user.dto.UpdateUserRequest;
import com.anvorax.user.dto.UserResponse;
import com.anvorax.user.entity.User;
import com.anvorax.user.mapper.UserMapper;
import com.anvorax.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

	private final UserRepository userRepository;
	private final UserMapper userMapper;

	@Transactional(readOnly = true)
	public User requireById(UUID userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> ResourceNotFoundException.of("User", userId));
	}

	@Transactional(readOnly = true)
	public UserResponse getOwnProfile(UUID userId) {
		return userMapper.toUserResponse(requireById(userId));
	}

	@Transactional(readOnly = true)
	public PublicUserResponse getByUsername(String username) {
		return userRepository.findByUsernameIgnoreCase(username)
				.map(userMapper::toPublicUserResponse)
				.orElseThrow(() -> ResourceNotFoundException.of("User", username));
	}

	@Transactional
	public UserResponse updateOwnProfile(UUID userId, UpdateUserRequest request) {
		User user = requireById(userId);
		if (request.displayName() != null) {
			user.setDisplayName(request.displayName());
		}
		if (request.avatarUrl() != null) {
			user.setAvatarUrl(request.avatarUrl());
		}
		if (request.bio() != null) {
			user.setBio(request.bio());
		}
		return userMapper.toUserResponse(userRepository.save(user));
	}
}
