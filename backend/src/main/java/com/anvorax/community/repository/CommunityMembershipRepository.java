package com.anvorax.community.repository;

import com.anvorax.community.entity.CommunityMembership;
import com.anvorax.community.model.CommunityModels.CommunityRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CommunityMembershipRepository extends JpaRepository<CommunityMembership, UUID> {

	Optional<CommunityMembership> findByCommunityIdAndMemberUserId(UUID communityId, UUID memberUserId);

	List<CommunityMembership> findByMemberUserId(UUID memberUserId);

	long countByCommunityId(UUID communityId);

	boolean existsByCommunityIdAndMemberUserId(UUID communityId, UUID memberUserId);

	long countByCommunityIdAndRole(UUID communityId, CommunityRole role);
}