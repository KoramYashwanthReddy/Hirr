package com.hyrrapp.modules.support.analytics.performance.dto;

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
public class PerformanceComparisonRequest {
    private String entityType; // AGENT, TEAM, QUEUE, DEPARTMENT
    private List<String> entityIds;
    private String preset;
    private Instant startDate;
    private Instant endDate;
    private String companyId;
    private String timezone;
}

