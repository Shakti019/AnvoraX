package com.anvorax.moderation.entity;

import com.anvorax.common.entity.BaseEntity;
import com.anvorax.common.model.ContentType;
import com.anvorax.moderation.model.ModerationModels.ReportDecision;
import com.anvorax.moderation.model.ModerationModels.ReportStatus;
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
@Table(name = "content_reports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContentReport extends BaseEntity {

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 30)
	private ContentType targetType;

	@Column(name = "target_id", nullable = false)
	private String targetId;

	@Column(name = "reporter_user_id", nullable = false)
	private UUID reporterUserId;

	@Column(nullable = false, length = 120)
	private String reason;

	@Column(length = 1000)
	private String details;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	@Builder.Default
	private ReportStatus status = ReportStatus.OPEN;

	@Column(name = "moderator_user_id")
	private UUID moderatorUserId;

	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private ReportDecision decision;

	@Column(length = 1000)
	private String note;
}