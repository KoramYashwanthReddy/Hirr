package com.hyrrapp.modules.support.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAuditSummaryDto {
    private String runId;
    private String executionStatus;
    private int auditedComponents;
    private int totalFindings;
    private int criticalAndHighFindings;
    private int completedChecks;
    private int failedChecks;
    private int unverifiedChecks;
    private Map<String, Long> findingsBySeverity;
    private Map<String, Long> findingsByCategory;
    private Map<String, Long> findingsByStatus;
    private VerificationSummaryDto verificationSummary;
}

