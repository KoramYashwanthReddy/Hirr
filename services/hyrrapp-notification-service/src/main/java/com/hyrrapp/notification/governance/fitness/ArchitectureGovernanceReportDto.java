package com.hyrrapp.notification.governance.fitness;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArchitectureGovernanceReportDto {

    private int totalRulesEvaluated;
    private int rulesPassed;
    private int rulesFailed;
    private int totalViolationsFound;
    private int activeWaiversApplied;
    private int expiredWaiversDetected;
    private int blockingViolations;
    private double complianceScorePercent;
    private String governanceStatus; // PASS, FAIL, WAIVED_PASS
    private String architectureClassification; // MODULAR_MONOLITH, HYBRID_TRANSITIONAL, INDEPENDENT_MICROSERVICES
    private Instant evaluatedAt;

    @Builder.Default
    private List<ArchitectureViolation> violations = new ArrayList<>();

    @Builder.Default
    private List<ArchitectureExceptionEntry> activeWaivers = new ArrayList<>();

    @Builder.Default
    private List<ArchitectureExceptionEntry> expiredWaivers = new ArrayList<>();
}

