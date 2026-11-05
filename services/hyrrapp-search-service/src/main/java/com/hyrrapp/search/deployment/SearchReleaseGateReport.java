package com.hyrrapp.search.deployment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Composite audit and release gate evaluation report (Module 50).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchReleaseGateReport {

    private String serviceName;
    private String version;
    private Instant evaluatedAt;
    private SearchReleaseStatus overallStatus;
    private boolean readyForRelease;
    private int totalChecks;
    private int passedChecks;
    private int failedChecks;
    private int warningChecks;
    private List<SearchReleaseCheck> checks;
    private Map<String, Object> environmentMetadata;
}

