package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalationDashboardMetricsResponse {

    private long totalOpenEscalations;
    private long criticalPriorityEscalations;
    private long unassignedEscalations;
    private long awaitingAcknowledgementEscalations;
    private long breachedDeadlineEscalations;
    private long executiveComplaintsUnderReview;
    private long awaitingDecisionEscalations;
    private long recentlyResolvedEscalations;
    private long majorIncidentLinkedEscalations;
}

