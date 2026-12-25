package com.yourapp.audiobook.audit;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.PageResponse;
import com.yourapp.audiobook.common.SlugUtils;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(
            UserPrincipal actor,
            String action,
            String entityType,
            String entityId,
            String details
    ) {
        UUID actorId = actor != null ? actor.id() : null;
        String email = actor != null ? actor.email() : "system";
        String role = actor != null ? actor.role().name() : "SYSTEM";
        auditLogRepository.save(new AuditLog(actorId, email, role, action, entityType, entityId, details));
    }

    @Transactional
    public void recordSystem(String actorEmail, String actorRole, String action, String entityType, String entityId, String details) {
        auditLogRepository.save(new AuditLog(null, actorEmail, actorRole, action, entityType, entityId, details));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String action, String entityType, String actorEmail, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<AuditLogResponse> result = auditLogRepository.search(
                SlugUtils.trimToNull(action),
                SlugUtils.trimToNull(entityType),
                SlugUtils.trimToNull(actorEmail),
                PageRequest.of(safePage, safeSize)
        ).map(AuditLogResponse::from);
        return PageResponse.from(result);
    }
}
