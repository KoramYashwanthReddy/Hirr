package com.hyrrapp.search.governance.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Immutable snapshot of all active search configuration across functional domains (Module 57).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchCentralizedConfigSnapshot {

    private long version;
    private LocalDateTime activatedAt;
    private String activatedBy;
    private String activationReason;

    // Query execution settings
    private int defaultPageSize;
    private int maxPageSize;
    private int maxQueryLength;
    private int maxResultWindow;

    // Reliability & capacity settings
    private int maxConcurrentSearches;
    private long searchTimeoutMs;
    private int maxRetryAttempts;

    // Active feature flags
    private Map<String, Boolean> activeFeatureFlags;

    // Active relevance parameters summary
    private Map<String, Object> relevanceWeightsSummary;
}

