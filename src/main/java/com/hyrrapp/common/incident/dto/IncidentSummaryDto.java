package com.hyrrapp.common.incident.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentSummaryDto {
    private long totalIncidents;
    private long activeIncidents;
    private long sev1Incidents;
    private long sev2Incidents;
    private long sev3Incidents;
    private long sev4Incidents;
    private long suspectedBreaches;
    private long pendingContainmentActions;
    private long unassignedIncidents;
    private long totalEventsObserved;
    private long totalEvidenceCollected;
    private Map<String, Long> statusBreakdown;
    private Map<String, Long> categoryBreakdown;
    private double meanTimeToTriageMinutes;
    private double meanTimeToContainMinutes;
}

