package com.wattpay.wattpay_backend.service.Admin;

import com.wattpay.wattpay_backend.dto.responses.AdminAuditLogDto;
import com.wattpay.wattpay_backend.model.AdminAuditLog;
import com.wattpay.wattpay_backend.repository.AdminAuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminAuditLogService {

    private final AdminAuditLogRepository repository;

    public void record(String actorEmail, String action, String entityType, String entityId, String summary, String metadata) {
        repository.save(AdminAuditLog.builder()
                .actorEmail(actorEmail)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .summary(summary)
                .metadata(metadata)
                .build());
    }

    public List<AdminAuditLogDto> list() {
        return repository.findTop200ByOrderByCreatedAtDesc()
                .stream()
                .map(log -> new AdminAuditLogDto(
                        log.getId(),
                        log.getActorEmail(),
                        log.getAction(),
                        log.getEntityType(),
                        log.getEntityId(),
                        log.getSummary(),
                        log.getMetadata(),
                        log.getCreatedAt()
                ))
                .toList();
    }
}
