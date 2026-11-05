package com.hyrrapp.search.governance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * High-level administrative overview of the search platform, health, domains, and operational posture (Module 41).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchGovernanceOverviewDto {

    private String platformName;
    private String version;
    private String clusterEngine;
    private String clusterStatus;
    private String clusterHealthMessage;
    private List<String> clusterHosts;
    private boolean openSearchEnabled;
    private int totalManagedIndices;
    private int activeIndices;
    private int plannedIndices;
    private List<String> supportedDomains;
    private boolean destructiveOperationsPermitted;
    private Map<String, Object> queryLimits;
    private Map<String, Boolean> activeFeatureFlags;
    private Instant lastAuditTimestamp;
}

