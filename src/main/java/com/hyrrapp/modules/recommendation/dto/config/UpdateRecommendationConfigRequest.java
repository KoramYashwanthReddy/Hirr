package com.hyrrapp.modules.recommendation.dto.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload submitted by authorized administrators to update global or tenant-level recommendation configuration.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRecommendationConfigRequest {

    private Boolean engineEnabled;
    private Boolean jobsEnabled;
    private Boolean similarJobsEnabled;
    private Boolean companiesEnabled;
    private Boolean peopleEnabled;
    private Boolean candidatesEnabled;
    private Boolean skillsEnabled;
    private Boolean careerGrowthEnabled;
    private Boolean hiringActionsEnabled;
    private Boolean interviewPrepEnabled;

    @Min(value = 1, message = "Default page size must be at least 1")
    @Max(value = 50, message = "Default page size cannot exceed 50")
    private Integer defaultPageSize;

    @Min(value = 1, message = "Max page size must be at least 1")
    @Max(value = 100, message = "Max page size cannot exceed 100")
    private Integer maxPageSize;

    @Min(value = 0, message = "Minimum match score cannot be negative")
    @Max(value = 100, message = "Minimum match score cannot exceed 100")
    private Integer minMatchScore;

    @Min(value = 1, message = "Cache TTL must be at least 1 minute")
    @Max(value = 1440, message = "Cache TTL cannot exceed 1440 minutes")
    private Integer cacheTtlMinutes;

    @Min(value = 1, message = "Refresh interval must be at least 1 hour")
    @Max(value = 168, message = "Refresh interval cannot exceed 168 hours")
    private Integer refreshIntervalHours;
}
