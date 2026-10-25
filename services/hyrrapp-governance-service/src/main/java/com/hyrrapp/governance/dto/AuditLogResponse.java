package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogResponse {
    private Long id;
    private String eventRef;
    private Long actorId;
    private String actorEmail;
    private String actorRole;
    private Long targetId;
    private String targetEmail;
    private String action;
    private String category;
    private String resourceType;
    private String resourceId;
    private String outcome; // SUCCESS, FAILURE, ATTEMPTED
    private String severity; // INFO, WARNING, CRITICAL, COMPLIANCE
    private Long tenantId;
    private String correlationId;
    private String details;
    private String sanitizedMetadata;
    private String ipAddress;
    private String integrityHash;
    private String previousHash;
    private LocalDateTime timestamp;
}
