package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCommunicationsWorkspaceMetricsResponse {

    private long totalDrafts;
    private long pendingApproval;
    private long approvedUnpublished;
    private long publishedTotal;
    private long scheduledPublications;
    private long activeRecoveryUpdates;
    private long degradedServicesCount;
    private long failedDeliveriesCount;
}

