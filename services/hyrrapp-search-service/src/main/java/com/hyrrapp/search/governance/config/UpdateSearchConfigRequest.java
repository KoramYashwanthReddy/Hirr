package com.hyrrapp.search.governance.config;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Mutation request payload for updating search platform configuration (Module 57).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSearchConfigRequest {

    private String changeReason;
    private Integer defaultPageSize;
    private Integer maxPageSize;
    private Integer maxQueryLength;
    private Integer maxConcurrentSearches;
    private Long searchTimeoutMs;
    private Integer maxRetryAttempts;
    private Map<String, Boolean> featureFlagUpdates;
    private Map<String, Double> relevanceWeightUpdates;
}

