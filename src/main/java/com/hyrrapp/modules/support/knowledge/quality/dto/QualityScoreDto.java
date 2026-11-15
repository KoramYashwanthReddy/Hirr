package com.hyrrapp.modules.support.knowledge.quality.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityScoreDto {
    private String articleId;
    private String articleTitle;
    private int overallScore; // 0 - 100
    private String qualityStatus; // EXCELLENT, GOOD, NEEDS_IMPROVEMENT, POOR, INSUFFICIENT_EVIDENCE
    private String policyVersion; // e.g. "v1.0"
    private int checklistScore; // max 40
    private int helpfulnessScore; // max 30
    private int freshnessScore; // max 20
    private int findingPenalty; // deductions for open findings
    private int openFindingsCount;
    private boolean hasCriticalFindings;
    private boolean isReviewOverdue;
    private boolean hasInsufficientEvidence;
    private String limitationsDisclaimer;
    private LocalDateTime calculatedAt;
}

