package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DecisionEligibilityResponse {

    private Long applicationId;
    private Long companyId;
    private ApplicationStatus currentStatus;
    private Boolean isEligible;
    private List<String> blockingReasons;
    private List<String> warnings;
    private Boolean evaluationsComplete;
    private Integer completedInterviewCount;
    private Integer totalInterviewCount;
    private BigDecimal aggregateEvaluationScore;
    private String consensusRecommendation;
    private Boolean existingActiveDecision;
    private Long activeDecisionId;
    private String activeDecisionStatus;
    private Boolean requiresApproval;
    private List<String> permittedActions;
}

