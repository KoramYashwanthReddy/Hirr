package com.hyrrapp.modules.referral.superadmin.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditTimelineItemDto {

    private Integer sequenceNumber;
    private String eventUuid;
    private String eventType;
    private String displayName;
    private String actionCategory;
    private String actorDisplayName;
    private String actorRole;
    private String outcome;
    private String changeSummary;
    private LocalDateTime occurredAt;
    private String correlationId;
    private String ledgerTransactionReference;
    private boolean authoritative;
    private String evidenceGapNotice;
}

