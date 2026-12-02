package com.thc.admin.dto;

import com.thc.audit.AuditLog;
import java.time.Instant;

public record AuditLogDto(
        String id,
        String actorUserId,
        String actorEmail,
        String action,
        String entityType,
        String entityId,
        String details,
        Instant createdAt
) {
    public static AuditLogDto from(AuditLog log) {
        return new AuditLogDto(
                log.getId(),
                log.getActorUserId(),
                log.getActorEmail(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getCreatedAt()
        );
    }
}
