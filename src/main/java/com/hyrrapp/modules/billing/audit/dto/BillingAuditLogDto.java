package com.hyrrapp.modules.billing.audit.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingAuditLogDto {

    private Long id;
    private String eventId;
    private Long actorId;
    private String actorEmail;
    private String actorRole;
    private String actorType;
    private Long tenantId;
    private Long billingAccountId;
    private Long organizationId;
    private String eventCategory;
    private String action;
    private String targetEntity;
    private String targetEntityId;
    private String safeSummary;
    private String reason;
    private String ipAddress;
    private String outcome;
    private String severity;
    private String requestCorrelationId;
    private String causationId;
    private String idempotencyKey;
    private String diffJson;
    private String metadataJson;
    private String integrityHash;
    private String previousRecordHash;
    private String chainPartitionKey;
    private Long chainSequence;
    private LocalDateTime createdAt;
}
