package com.hyrrapp.search.slo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Diagnostic reliability assessment report for HUSP (Module 55).
 * Encapsulates SLI measurements, SLO compliance, error budget status, active incidents, and component health.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchReliabilityAssessmentReport {

    private LocalDateTime assessmentTimestamp;
    private String overallReliabilityStatus; // "HEALTHY", "DEGRADED", "INCIDENT_ACTIVE"
    private double currentAvailabilityPercent;
    private double currentP95LatencyMs;
    private double currentIngestionSuccessPercent;
    private Map<SearchSliType, SearchSloTarget> sloTargets;
    private Map<SearchSliType, Double> measuredSlis;
    private Map<SearchSliType, Boolean> sloCompliance;
    private Map<SearchSliType, SearchErrorBudget> errorBudgets;
    private List<SearchIncidentRecord> activeIncidents;
    private Map<String, String> componentHealth;
    private List<String> reliabilityAlerts;
    private List<String> actionableRecommendations;
}

