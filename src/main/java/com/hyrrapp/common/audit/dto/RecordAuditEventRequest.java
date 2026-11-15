package com.hyrrapp.common.audit.dto;

import lombok.*;

import java.time.Instant;
import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordAuditEventRequest {
    private String eventType;
    private String eventCategory;
    private String actorType;
    private String actorId;
    private String actorEmail;
    private String actorRole;
    private Long companyId;
    private String companyScope;
    private String targetResourceType;
    private String targetResourceId;
    private String action;
    private String outcome;
    private String reason;
    private String correlationId;
    private String sourceComponent;
    private Map<String, Object> metadata;
    private String retentionCategory;
    private String chainPartitionKey;
    private Instant eventTimestamp;
}

