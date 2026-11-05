package com.hyrrapp.search.readiness;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * High-level assessment report encapsulating the enterprise acceptance decision
 * and production readiness certification for HUSP (Module 59).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterpriseAcceptanceAssessment {
    private String assessmentId;
    private LocalDateTime assessmentTimestamp;
    private ProductionReadinessStatus overallDecision;
    private String decisionSummary;
    private int totalGatesEvaluated;
    private int passedGatesCount;
    private double gatePassRatePercent;
    private int activeCriticalDefects;
    private int activeHighDefects;
    private Map<ProductionReadinessStatus, Long> gateStatusBreakdown;
    private List<ProductionReadinessGateResult> gateResults;
    private List<String> majorStrengths;
    private List<String> operationalRecommendations;
}

