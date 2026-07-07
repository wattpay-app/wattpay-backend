package com.wattpay.wattpay_backend.dto.responses;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class AdminAuditLogDto {
    private Long id;
    private String actorEmail;
    private String action;
    private String entityType;
    private String entityId;
    private String summary;
    private String metadata;
    private LocalDateTime createdAt;
}
