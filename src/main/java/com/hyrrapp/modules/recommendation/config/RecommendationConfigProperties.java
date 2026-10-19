package com.hyrrapp.modules.recommendation.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Type-safe configuration properties for the HirrApp Recommendation Engine.
 * Configured under prefix "hyrrapp.recommendation".
 */
@Component
@ConfigurationProperties(prefix = "hyrrapp.recommendation")
@Validated
@Getter
@Setter
public class RecommendationConfigProperties {

    /** Master switch for the recommendation engine */
    private boolean engineEnabled = true;

    /** Category-specific switches */
    private boolean jobsEnabled = true;
    private boolean similarJobsEnabled = true;
    private boolean companiesEnabled = true;
    private boolean peopleEnabled = true;
    private boolean candidatesEnabled = true;
    private boolean skillsEnabled = true;
    private boolean careerGrowthEnabled = true;
    private boolean hiringActionsEnabled = true;
    private boolean interviewPrepEnabled = true;

    /** Default pagination page size */
    @Min(value = 1, message = "Default page size must be at least 1")
    @Max(value = 50, message = "Default page size cannot exceed 50")
    private int defaultPageSize = 20;

    /** Maximum allowed pagination page size */
    @Min(value = 1, message = "Max page size must be at least 1")
    @Max(value = 100, message = "Max page size cannot exceed 100")
    private int maxPageSize = 50;

    /** Global minimum match score threshold (0 - 100) */
    @Min(value = 0, message = "Minimum match score cannot be negative")
    @Max(value = 100, message = "Minimum match score cannot exceed 100")
    private int minMatchScore = 0;

    /** Cache time-to-live in minutes */
    @Min(value = 1, message = "Cache TTL must be at least 1 minute")
    @Max(value = 1440, message = "Cache TTL cannot exceed 1440 minutes (24h)")
    private int cacheTtlMinutes = 60;

    /** Periodic recommendation refresh interval in hours */
    @Min(value = 1, message = "Refresh interval must be at least 1 hour")
    @Max(value = 168, message = "Refresh interval cannot exceed 168 hours (7 days)")
    private int refreshIntervalHours = 24;

    /** Category-specific minimum match scores */
    @Min(0) @Max(100)
    private int jobsMinScore = 0;

    @Min(0) @Max(100)
    private int candidatesMinScore = 0;

    @Min(0) @Max(100)
    private int companiesMinScore = 0;

    @Min(0) @Max(100)
    private int peopleMinScore = 0;

    /** Unified Ranking & Scoring Engine Properties (Module 21) */
    private boolean rankingEnabled = true;
    private String rankingStrategy = "UNIFIED_HYBRID";
    private double rankingFreshnessWeight = 0.15;
    private double rankingPreferenceWeight = 0.20;
    private double rankingMinScoreThreshold = 0.0;
    private int rankingCandidatePoolLimit = 200;

    /** Diversity, Freshness & Duplicate Suppression Properties (Module 22) */
    private boolean diversityEnabled = true;
    private int maxPerCompany = 2;
    private int maxPerCategory = 3;
    private int freshnessDecayDays = 30;
    private double freshnessMaxBoost = 15.0;
    private int impressionCooldownDays = 7;
    private double impressionFatiguePenalty = 10.0;
    private double nearDuplicateThreshold = 0.85;
}
