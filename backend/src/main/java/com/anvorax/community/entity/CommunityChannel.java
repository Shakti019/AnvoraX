package com.anvorax.community.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.community.model.CommunityModels.ChannelKind;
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
@Table(name = "community_channels")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommunityChannel extends BaseEntity {

	@Column(name = "community_id", nullable = false)
	private UUID communityId;

	@Column(nullable = false, length = 80)
	private String slug;

	@Column(nullable = false, length = 80)
	private String name;

	@Column(length = 160)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	@Builder.Default
	private ChannelKind kind = ChannelKind.TEXT;

	@Column(name = "created_by_user_id", nullable = false)
	private UUID createdByUserId;

	@Builder.Default
	private boolean deleted = false;
}