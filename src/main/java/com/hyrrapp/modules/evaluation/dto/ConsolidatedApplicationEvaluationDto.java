package com.hyrrapp.modules.evaluation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsolidatedApplicationEvaluationDto {
    private Long applicationId;
    private String candidateName;
    private String candidateEmail;
    private Long jobId;
    private String jobTitle;
    private Long companyId;

    // Consensus Metrics (Deterministic)
    private BigDecimal consensusScore; // Average of overall scores across all submitted rounds
    private String consensusRecommendation; // e.g. "STRONG_HIRE", "HIRE", "HOLD", "NO_HIRE", "SPLIT"
    private String readinessStatus; // "READY_FOR_DECISION", "PENDING_FEEDBACK", "SPLIT_PANEL"
    private Boolean decisionAllowed;

    private int totalRounds;
    private int completedRounds;
    private int pendingRounds;

    @Builder.Default
    private List<RoundEvaluationSummaryDto> rounds = new ArrayList<>();

    @Builder.Default
    private List<InterviewerScorecardDetailDto> evaluations = new ArrayList<>();

    private LocalDateTime latestEvaluationSubmittedAt;
}

