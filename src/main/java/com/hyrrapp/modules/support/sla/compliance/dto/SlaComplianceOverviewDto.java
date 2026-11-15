package com.hyrrapp.modules.support.sla.compliance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaComplianceOverviewDto {

    private String reportingPeriod;
    private Instant fromTime;
    private Instant toTime;
    private String companyId;
    private long totalApplicableTickets;
    private SlaMetricBreakdownDto firstResponse;
    private SlaMetricBreakdownDto resolution;
    private SlaBreachSummaryDto breachSummary;
    private List<SlaPriorityComplianceDto> priorityBreakdown;
    private List<SlaQueueComplianceDto> queueBreakdown;
    private int activeInvestigationsCount;
    private int pendingCorrectiveActionsCount;
    private Instant generatedAt;
}

