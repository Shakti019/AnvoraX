package com.anvorax.community.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.community.model.CommunityModels.CommunityRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "community_memberships")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommunityMembership extends BaseEntity {

	@Column(name = "community_id", nullable = false)
	private UUID communityId;

	@Column(name = "member_user_id", nullable = false)
	private UUID memberUserId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	@Builder.Default
	private CommunityRole role = CommunityRole.MEMBER;

	@Builder.Default
	private boolean subscribed = true;

	@Builder.Default
	private boolean muted = false;
}