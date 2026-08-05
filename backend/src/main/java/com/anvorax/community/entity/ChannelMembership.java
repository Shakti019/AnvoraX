package com.anvorax.community.entity;

import com.anvorax.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "channel_memberships")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChannelMembership extends BaseEntity {

	@Column(name = "channel_id", nullable = false)
	private UUID channelId;

	@Column(name = "member_user_id", nullable = false)
	private UUID memberUserId;

	@Builder.Default
	private boolean subscribed = true;
}