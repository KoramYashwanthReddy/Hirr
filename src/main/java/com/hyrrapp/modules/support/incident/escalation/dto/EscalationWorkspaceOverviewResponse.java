package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationWorkspaceOverviewResponse {

    private EscalationDashboardMetricsResponse metrics;
    private List<SupportEscalationResponse> recentEscalations;
    private List<ExecutiveComplaintResponse> pendingComplaints;
    private List<EscalationDecisionResponse> recentDecisions;
}

