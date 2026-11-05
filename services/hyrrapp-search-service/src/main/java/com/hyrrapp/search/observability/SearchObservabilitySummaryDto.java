package com.hyrrapp.search.observability;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Operational telemetry summary for SREs and platform administrators (Module 45).
 */
@Value
@Builder
public class SearchObservabilitySummaryDto {
    LocalDateTime timestamp;
    String status;
    long totalRequests;
    Map<String, Long> requestsByDomain;
    Map<String, Long> requestsByStatus;
    Map<String, Object> cacheMetrics;
    Map<String, Object> ingestionMetrics;
    long activeTombstonesCount;
    Map<String, String> componentHealth;
}

