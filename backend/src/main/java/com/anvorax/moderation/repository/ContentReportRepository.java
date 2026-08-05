package com.anvorax.moderation.repository;

import com.anvorax.common.model.ContentType;
import com.anvorax.moderation.entity.ContentReport;
import com.anvorax.moderation.model.ModerationModels.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ContentReportRepository extends JpaRepository<ContentReport, UUID> {

	Page<ContentReport> findByStatusOrderByCreatedAtAsc(ReportStatus status, Pageable pageable);

	List<ContentReport> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(ContentType targetType, String targetId);

	long countByStatus(ReportStatus status);

	long countByReporterUserId(UUID reporterUserId);
}