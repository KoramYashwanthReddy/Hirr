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
public class QueuePerformanceDto {
    private String queueId;
    private String queueName;
    private String scopeType;
    private String companyId;
    private long currentBacklog;
    private long unassignedCount;
    private long intakeCount;
    private long completionCount;
    private long netBacklogChange;
    private Map<String, Long> priorityDistribution;
    private Map<String, Long> agingBuckets;
    private Double avgResolutionDurationMinutes;
    private long sampleSize;
    private String dataCompleteness;
}

