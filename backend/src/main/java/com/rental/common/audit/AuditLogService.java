package com.rental.common.audit;

import java.util.UUID;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rental.common.error.RequestIdFilter;

/**
 * Writes audit entries in the caller's transaction (spec section 23). Never
 * log or store passwords, tokens or PII.
 */
@Service
public class AuditLogService {

    private final AuditLogRepository repository;
    private final ObjectMapper objectMapper;

    public AuditLogService(AuditLogRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void record(Long actorUserId, String action, String entityType, Long entityId,
            Object before, Object after) {
        String requestId = MDC.get(RequestIdFilter.ATTRIBUTE);
        record(actorUserId, action, entityType, entityId, before, after, requestId);
    }

    @Transactional
    public void record(Long actorUserId, String action, String entityType, Long entityId,
            Object before, Object after, String requestId) {
        repository.save(new AuditLog(actorUserId, action, entityType, entityId,
                toJson(before), toJson(after), toUuid(requestId)));
    }

    private JsonNode toJson(Object value) {
        return value == null ? null : objectMapper.valueToTree(value);
    }

    private UUID toUuid(String requestId) {
        if (requestId == null || requestId.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(requestId);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
