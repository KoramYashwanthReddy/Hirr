package com.hyrrapp.modules.support.verification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SensitiveOperationExecutionResult {
    private boolean success;
    private String operationId;
    private String targetResourceType;
    private String targetResourceId;
    private String executionStatus; // EXECUTED, REJECTED, FAILED
    private String outcomeMessage;
    private String challengeId;
    private String auditId;
    private Instant executedAt;
    private Map<String, Object> details;
}

