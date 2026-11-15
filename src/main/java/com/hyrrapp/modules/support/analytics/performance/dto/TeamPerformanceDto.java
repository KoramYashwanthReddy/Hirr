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
public class TeamPerformanceDto {
    private String teamId;
    private String teamName;
    private String departmentId;
    private int activeMemberCount;
    private long currentBacklog;
    private long ticketsCreatedInPeriod;
    private long ticketsResolvedInPeriod;
    private long netThroughput;
    private Double avgResolutionDurationMinutes;
    private Double medianResolutionDurationMinutes;
    private Map<String, Long> backlogByPriority;
    private Map<String, Long> agingBuckets;
    private Map<String, Long> memberWorkloadDistribution;
    private Map<String, Long> categoryBreakdown;
    private long sampleSize;
    private String dataCompleteness;
}

