package com.thc.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(Long actorUserId, String actorEmail, String action, String entityType, String entityId, String details) {
        AuditLog log = new AuditLog();
        log.setActorUserId(actorUserId);
        log.setActorEmail(actorEmail);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public List<AuditLog> recentLogs() {
        return auditLogRepository.findTop100ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public String exportCsv() {
        StringBuilder sb = new StringBuilder("id,timestamp,actor_user_id,actor_email,action,entity_type,entity_id,details\n");
        for (AuditLog log : auditLogRepository.findTop100ByOrderByCreatedAtDesc()) {
            sb.append(log.getId()).append(',')
              .append(csvEscape(String.valueOf(log.getCreatedAt()))).append(',')
              .append(log.getActorUserId() == null ? "" : log.getActorUserId()).append(',')
              .append(csvEscape(log.getActorEmail())).append(',')
              .append(csvEscape(log.getAction())).append(',')
              .append(csvEscape(log.getEntityType())).append(',')
              .append(csvEscape(log.getEntityId())).append(',')
              .append(csvEscape(log.getDetails())).append('\n');
        }
        return sb.toString();
    }

    private String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
