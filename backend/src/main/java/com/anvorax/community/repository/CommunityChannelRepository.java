package com.anvorax.community.repository;

import com.anvorax.community.entity.CommunityChannel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CommunityChannelRepository extends JpaRepository<CommunityChannel, UUID> {

	List<CommunityChannel> findByCommunityIdAndDeletedFalseOrderByCreatedAtAsc(UUID communityId);

	Optional<CommunityChannel> findByCommunityIdAndSlugIgnoreCaseAndDeletedFalse(UUID communityId, String slug);

	long countByCommunityIdAndDeletedFalse(UUID communityId);
}