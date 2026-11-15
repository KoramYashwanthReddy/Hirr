package com.hyrrapp.common.audit.dto;

import lombok.*;

import java.time.Instant;
import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditSummaryDto {
    private long totalEvents;
    private long eventsLast24h;
    private long totalEvidenceItems;
    private long activeLegalHolds;
    private long totalRetentionPolicies;
    private long totalCheckpoints;
    private long totalReports;
    private String globalLatestHash;
    private Long globalCurrentSequence;
    private String globalChainStatus; // VERIFIED, TAMPER_DETECTED, UNVERIFIED
    private Map<String, Long> eventsByCategory;
    private Instant generatedAt;
}

