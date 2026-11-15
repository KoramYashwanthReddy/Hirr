package com.hyrrapp.common.operations.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsSummaryDto {
    private long totalChecklistItems;
    private long totalAssessments;
    private long activeAssessments;
    private long blockedAssessments;
    private long approvedAssessments;
    private long totalApprovedAssessments;
    private long activeRunbooks;
    private long totalActiveRunbooks;
    private long totalRunbooks;
    private long totalDrillsConducted;
    private long totalDrillsExecuted;
    private long drillsSuccessful;
    private long totalActiveExceptions;
    private long activeExceptions;
    private long totalOpenRisks;
    private long totalRisks;
    private long openRisks;
    private BigDecimal latestReadinessScore;
    private Double averageReadinessScore;
    private String latestAssessmentStatus;
    private String latestReleaseVersion;
    private Map<String, Long> itemsByCategory;
    private Map<String, Long> itemsByDimension;
    private Instant generatedAt;
}
