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
public class DepartmentPerformanceDto {
    private String departmentId;
    private String departmentName;
    private String code;
    private int teamCount;
    private long totalActiveBacklog;
    private long periodResolutions;
    private Double avgResolutionDurationMinutes;
    private Map<String, Long> teamContribution;
    private Map<String, Long> priorityBreakdown;
    private Map<String, Long> categoryBreakdown;
    private long sampleSize;
    private String dataCompleteness;
}

