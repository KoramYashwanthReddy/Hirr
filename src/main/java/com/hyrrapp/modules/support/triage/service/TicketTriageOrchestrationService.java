package com.hyrrapp.modules.support.triage.service;

import com.hyrrapp.modules.support.triage.dto.TicketTriageOverviewResponse;
import com.hyrrapp.modules.support.triage.dto.TriageWorkspaceMetricsResponse;

public interface TicketTriageOrchestrationService {
    TicketTriageOverviewResponse getTriageOverview(String ticketReference);
    TicketTriageOverviewResponse runFullTriage(String ticketReference, String actorUserId, String actorRole);
    TriageWorkspaceMetricsResponse getWorkspaceMetrics();
}

