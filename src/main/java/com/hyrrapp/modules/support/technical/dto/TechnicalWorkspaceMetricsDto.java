package com.hyrrapp.modules.support.technical.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TechnicalWorkspaceMetricsDto {

    private long totalCases;
    private long openCases;
    private long triagedCases;
    private long inProgressCases;
    private long waitingCases;
    private long resolvedCases;
    private long closedCases;

    private long myActiveCases;
    private long unassignedCases;

    private long criticalSeverityCases;
    private long highSeverityCases;
    private long p1PriorityCases;
    private long p2PriorityCases;

    private long pendingHandoffsToMe;
    private long totalPendingHandoffs;

    private Map<String, Long> casesByCategory;
    private Map<String, Long> casesByReproductionStatus;
}

