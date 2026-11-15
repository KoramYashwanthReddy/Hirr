package com.hyrrapp.modules.support.audit.platform.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportAuditEventDto {

    private String eventId;
    private String eventType;
    private String eventCategory;
    private String actorType;
    private String actorId;
    private String actorEmail;
    private String actorRole;
    private String companyScope;
    private String targetResourceType;
    private String targetResourceId;
    private String action;
    private String outcome;
    private String reason;
    private String requestCorrelationId;
    private String sourceIp;
    private String diffJson;
    private String metadataJson;
    private String chainPartitionKey;
    private Long chainSequence;
    private String previousRecordHash;
    private String integrityHash;
    private Instant createdAt;
}

