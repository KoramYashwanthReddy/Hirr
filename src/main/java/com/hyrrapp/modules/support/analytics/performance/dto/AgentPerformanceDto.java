package com.hyrrapp.modules.support.analytics.performance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentPerformanceDto {
    private Long agentId;
    private String agentName;
    private String agentEmail;
    private String companyId;
    private long currentAssignedCount;
    private long openTickets;
    private long pendingTickets;
    private long inProgressTickets;
    private long highPriorityCount;
    private long ticketsAssignedInPeriod;
    private long ticketsResolvedInPeriod;
    private long reassignedAwayCount;
    private long reopenedTicketCount;
    private Double avgResolutionDurationMinutes;
    private Double medianResolutionDurationMinutes;
    private Map<String, Long> agingBuckets;
    private Map<String, Long> categoryBreakdown;
    private long sampleSize;
    private String dataCompleteness; // e.g. "FULL_ATTRIBUTION", "CURRENT_STATE_ONLY"
}

