package com.anvorax.common.service;

import com.anvorax.common.entity.AuditLog;
import com.anvorax.common.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;

import java.util.UUID;

/**
 * Single entry point for writing to the audit trail. Callers pass the actor and
 * the action; request metadata (IP, user agent) is picked up automatically when
 * a servlet request is in scope.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

	private final AuditLogRepository auditLogRepository;

	@Transactional
	public void record(UUID actorUserId, String action, String targetType, String targetId, String detail) {
		AuditLog log = AuditLog.builder()
				.actorUserId(actorUserId)
				.action(action)
				.targetType(targetType)
				.targetId(targetId)
				.detail(detail)
				.build();
		currentRequest().ifPresent(request -> {
			log.setIpAddress(clientIp(request));
			log.setUserAgent(truncate(request.getHeader("User-Agent"), 512));
		});
		auditLogRepository.save(log);
	}

	public void record(UUID actorUserId, String action) {
		record(actorUserId, action, null, null, null);
	}

	private java.util.Optional<HttpServletRequest> currentRequest() {
		if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
			return java.util.Optional.of(attributes.getRequest());
		}
		return java.util.Optional.empty();
	}

	private String clientIp(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank()) {
			return truncate(forwarded.split(",")[0].trim(), 64);
		}
		return truncate(request.getRemoteAddr(), 64);
	}

	private String truncate(String value, int max) {
		if (value == null) {
			return null;
		}
		return value.length() <= max ? value : value.substring(0, max);
	}
}
