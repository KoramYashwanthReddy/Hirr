package com.hyrrapp.modules.recommendation.dto.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Detailed representation of the effective recommendation engine configuration.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecommendationConfigResponse {

    private Long companyId;
    private boolean isTenantOverride;

    private boolean engineEnabled;
    private boolean jobsEnabled;
    private boolean similarJobsEnabled;
    private boolean companiesEnabled;
    private boolean peopleEnabled;
    private boolean candidatesEnabled;
    private boolean skillsEnabled;
    private boolean careerGrowthEnabled;
    private boolean hiringActionsEnabled;
    private boolean interviewPrepEnabled;

    private int defaultPageSize;
    private int maxPageSize;
    private int minMatchScore;
    private int cacheTtlMinutes;
    private int refreshIntervalHours;

    private String updatedBy;
    private LocalDateTime updatedAt;

    private Map<String, Boolean> categoryFeatureFlagStates;
}
