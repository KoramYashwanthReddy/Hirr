package com.hyrrapp.search.validation;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Top-level aggregated validation execution report across all evaluated HUSP domains.
 */
@Value
@Builder
public class ValidationExecutionReport {

    String runId;
    ValidationStatus overallStatus;
    LocalDateTime startedAt;
    LocalDateTime completedAt;
    long durationMs;

    long totalSourceRecords;
    long totalValid;
    long totalInvalid;
    long totalUnresolved;
    long totalSkipped;
    long totalErrors;
    long totalFindings;

    Map<ValidationSeverity, Long> findingsBySeverity;
    Map<ValidationCategory, Long> findingsByCategory;
    Map<String, DomainValidationReport> domainReports;
    List<String> coverageLimitations;
}

