package com.hyrrapp.search.validation;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

/**
 * Immutable audit representation of a search data validation finding.
 * Stripped of all sensitive data, passwords, or PII.
 */
@Value
@Builder
public class ValidationFinding {

    String findingId;
    String runId;
    String ruleId;
    SearchEntityType entityType;
    Long sourceId;
    String indexName;
    String fieldName;
    ValidationSeverity severity;
    ValidationCategory category;
    String expectedStatus;
    String actualStatus;
    String details;
    String remediationRecommendation;
    LocalDateTime detectedAt;
}

