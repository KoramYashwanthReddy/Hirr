package com.hyrrapp.modules.support.incident.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MajorIncidentDashboardOverviewDto {

    private long totalIncidentsCount;
    private long activeIncidentsCount;
    private long criticalSev1Count;
    private long highSev2Count;
    private long inTriageCount;
    private long unassignedCommanderCount;
    private long monitoringCount;
    private long resolvedLast24HoursCount;

    private Map<String, Long> countsBySeverity;
    private Map<String, Long> countsByStatus;
    private Map<String, Long> countsByCategory;

    private List<MajorIncidentResponse> recentIncidents;
}

