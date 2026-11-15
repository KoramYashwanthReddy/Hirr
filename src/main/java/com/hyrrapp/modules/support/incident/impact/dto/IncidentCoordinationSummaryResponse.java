package com.hyrrapp.modules.support.incident.impact.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCoordinationSummaryResponse {

    private Long incidentId;
    private String incidentReference;
    private long totalParticipatingDepartments;
    private long unacknowledgedDepartmentRequests;
    private long activeResponseRequests;
    private long blockedResponseRequests;
    private long overdueResponseRequests;
    private long completedResponseRequests;
    private long totalResponseRequests;
    private List<DepartmentParticipationResponse> departments;
}

