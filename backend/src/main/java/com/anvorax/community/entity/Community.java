package com.anvorax.community.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.community.model.CommunityModels.CommunityVisibility;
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
@Table(name = "communities")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Community extends BaseEntity {

	@Column(nullable = false, unique = true, length = 80)
	private String slug;

	@Column(nullable = false, length = 80)
	private String name;

	@Column(length = 160)
	private String description;

	@Column(name = "avatar_url", length = 512)
	private String avatarUrl;

	@Column(name = "owner_user_id", nullable = false)
	private UUID ownerUserId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	@Builder.Default
	private CommunityVisibility visibility = CommunityVisibility.PUBLIC;

	@Builder.Default
	private boolean deleted = false;
}