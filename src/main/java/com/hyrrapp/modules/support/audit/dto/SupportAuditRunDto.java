package com.hyrrapp.modules.support.audit.dto;

import com.hyrrapp.modules.support.audit.entity.AuditExecutionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportAuditRunDto {
    private String runId;
    private AuditExecutionStatus executionStatus;
    private String triggerType;
    private String triggeredBy;
    private String scope;
    private int totalComponents;
    private int totalChecks;
    private int completedChecks;
    private int failedChecks;
    private int unverifiedChecks;
    private int totalFindings;
    private int criticalFindings;
    private int highFindings;
    private int mediumFindings;
    private int lowFindings;
    private int informationalFindings;
    private String backendBuildStatus;
    private String backendTestStatus;
    private String frontendValidationStatus;
    private String databaseVerificationStatus;
    private String securityVerificationStatus;
    private String infrastructureStatus;
    private String summaryNotes;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}

