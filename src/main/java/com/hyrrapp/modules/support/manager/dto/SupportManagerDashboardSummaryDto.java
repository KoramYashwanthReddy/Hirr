package com.hyrrapp.modules.support.manager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportManagerDashboardSummaryDto {
    private long totalActiveTickets;
    private long openTickets;
    private long inProgressTickets;
    private long pendingTickets;
    private long resolvedTickets;
    private long closedTickets;

    private long unassignedTickets;
    private long slaBreachedTickets;
    private long slaApproachingTickets;
    private long activeEscalationsCount;
    private long criticalPriorityUnresolvedCount;
    private long highPriorityUnresolvedCount;

    private int totalQueuesCount;
    private int totalTeamsCount;
    private int totalDepartmentsCount;
    private int totalActiveAgents;

    private Instant calculatedAt;
    private String scopeType;
    private String scopeId;
}

