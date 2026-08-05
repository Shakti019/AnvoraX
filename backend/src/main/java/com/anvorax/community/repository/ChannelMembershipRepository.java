package com.anvorax.community.repository;

import com.anvorax.community.entity.ChannelMembership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ChannelMembershipRepository extends JpaRepository<ChannelMembership, UUID> {

	Optional<ChannelMembership> findByChannelIdAndMemberUserId(UUID channelId, UUID memberUserId);

	long countByChannelId(UUID channelId);
}