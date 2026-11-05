package com.hyrrapp.search.governance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

/**
 * Detailed governance policies, distinguishing configured, effective, and default parameters (Module 41).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchGovernancePolicyDto {

    // Query Bounds & Limits
    private int effectiveDefaultPageSize;
    private int effectiveMaxPageSize;
    private int defaultPageSize;
    private int maxPageSizeLimit;
    private int maxQueryLength;
    private int maxResultWindow;

    // Timeout Policies
    private int connectionTimeoutMs;
    private int socketTimeoutMs;

    // Security & Isolation Policies
    private boolean strictDynamicMapping;
    private boolean tenantIsolationEnforced;
    private boolean destructiveOperationsPermitted;
    private boolean piiSanitizationEnabled;

    // Governance Feature Flags
    private Map<String, Boolean> effectiveFeatureFlags;
    private Map<String, Boolean> defaultFeatureFlags;

    // Metadata
    private Instant lastUpdated;
    private String lastUpdatedBy;
}

