package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustSafetyAuditOverviewDto {

    // Appeals Metrics
    private long totalAppealsSubmitted;
    private long activeAppealsBacklog;
    private long appealsUpheldCount;
    private long appealsPartiallyUpheldCount;
    private long appealsOverturnedCount;
    private long appealsClosedWithoutDecisionCount;
    private double appealOverturnRate;
    private double avgAppealReviewDurationHours;
    private long appealsAwaitingFollowUpExecution;

    // Investigations Metrics
    private long totalInvestigations;
    private long openInvestigations;
    private long closedInvestigations;
    private Map<String, Long> investigationsByCategory;
    private Map<String, Long> investigationsBySeverity;

    // Enforcement Metrics
    private long totalEnforcementRecommendations;
    private long approvedEnforcementActions;
    private long executedEnforcementActions;
    private long failedExecutionAttempts;
    private double enforcementExecutionFailureRate;

    // Evidence Metrics
    private long registeredEvidenceCount;
    private long integrityVerificationChecks;
    private long integrityMismatchesFlagged;
    private long activeAccessGrantsCount;

    // Metadata
    private LocalDateTime generatedAt;
    private String reportingScope;
}

