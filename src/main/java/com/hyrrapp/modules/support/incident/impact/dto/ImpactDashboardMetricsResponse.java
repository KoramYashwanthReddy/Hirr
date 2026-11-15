package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImpactDashboardMetricsResponse {

    private long totalIncidents;
    private long incidentsWithoutAssessment;
    private long preliminaryAssessments;
    private long verifiedAssessments;
    private long requiringReassessment;
    private long unknownOrUncertainImpactAssessments;
    private long unacknowledgedDepartmentRequests;
    private long blockedResponseRequests;
    private long overdueResponseRequests;
}

