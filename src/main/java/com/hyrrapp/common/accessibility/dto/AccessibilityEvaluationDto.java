package com.hyrrapp.common.accessibility.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccessibilityEvaluationDto {
    private Long id;
    private String evaluationId;
    private String evaluationType;
    private String scopeUrl;
    private String pageName;
    private String wcagConformanceLevel;
    private String status;
    private Integer totalRulesEvaluated;
    private Integer passedRulesCount;
    private Integer failedRulesCount;
    private Integer warningRulesCount;
    private BigDecimal complianceScorePercent;
    private String evaluator;
    private Instant evaluatedAt;
    private String evidenceChecksumSha256;
    private String summaryNotes;
}

