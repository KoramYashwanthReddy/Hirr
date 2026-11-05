package com.hyrrapp.search.handover;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Final project handover assessment encapsulating the entire 60-module roadmap completion,
 * architectural boundaries, operational readiness, and handover sign-off (Module 60).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinalProjectHandoverAssessment {
    private String handoverId;
    private String projectName;
    private LocalDateTime handoverTimestamp;
    private ProjectHandoverStatus overallHandoverStatus;
    private String handoverDecisionSummary;
    private int totalModulesInRoadmap;
    private int completedModulesCount;
    private double roadmapCompletionPercent;
    private int totalBackendTestsPassing;
    private int totalFrontendTestsPassing;
    private int totalCombinedTestsPassing;
    private int activeCriticalDefects;
    private int activeHighDefects;
    private Map<String, Boolean> operationalChecklist;
    private List<ModuleCompletionSummary> canonicalModuleMatrix;
    private List<String> coreArchitecturalInvariants;
    private List<String> operationalHandoverRecommendations;
}

