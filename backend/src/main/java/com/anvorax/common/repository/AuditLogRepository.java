package com.anvorax.common.repository;

import com.anvorax.common.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

	java.util.List<AuditLog> findByActorUserIdOrderByCreatedAtDesc(UUID actorUserId);
}
