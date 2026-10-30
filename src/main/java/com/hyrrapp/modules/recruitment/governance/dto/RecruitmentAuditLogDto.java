package com.hyrrapp.modules.recruitment.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentAuditLogDto {
    private Long id;
    private String eventRef;
    private String eventType;
    private String actorType;
    private Long actorId;
    private String actorEmail;
    private String serviceIdentity;
    private Long tenantId;
    private String resourceType;
    private Long resourceId;
    private String action;
    private String outcome;
    private String dataClassification;
    private String details;
    private String sanitizedMetadata;
    private String ipAddress;
    private String correlationId;
    private String traceId;
    private String integrityHash;
    private String previousHash;
    private LocalDateTime timestamp;
}

