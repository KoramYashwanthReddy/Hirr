package com.hyrrapp.modules.support.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationalOverviewDto {
    private long totalCreated;
    private long totalResolved;
    private long currentBacklog;
    private long openTickets;
    private long pendingTickets;
    private long inProgressTickets;
    private long netBacklogChange;
    private Double avgResolutionDurationMinutes;
    private Double medianResolutionDurationMinutes;
    private Double reopenRatePercent;
    private Instant periodStart;
    private Instant periodEnd;
    private String timezone;
}

