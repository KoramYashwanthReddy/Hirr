package com.hyrrapp.search.validation;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Domain-specific validation findings and status summary.
 */
@Value
@Builder
public class DomainValidationReport {

    IndexFamily domain;
    ValidationStatus status;
    long scannedCount;
    long validCount;
    long invalidCount;
    long unresolvedCount;
    long skippedCount;
    long errorCount;
    List<ValidationFinding> findings;
    List<String> coverageLimitations;
    LocalDateTime startedAt;
    LocalDateTime completedAt;
    String errorMessage;
}

