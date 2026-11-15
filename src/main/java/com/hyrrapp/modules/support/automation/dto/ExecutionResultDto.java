package com.hyrrapp.modules.support.automation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutionResultDto {

    private String executionId;
    private String ruleId;
    private int versionNumber;
    private String versionId;
    private String triggerType;
    private String targetEntityReference;
    private String companyId;
    private String executionMode;
    private String evaluationOutcome; // MATCHED, NOT_MATCHED, INVALID_CONTEXT, SKIPPED, EVALUATION_FAILED
    private String overallOutcome; // COMPLETED, COMPLETED_WITH_ERRORS, FAILED, SKIPPED, DRY_RUN_COMPLETED
    private LocalDateTime startTime;
    private LocalDateTime completionTime;
    private Long durationMs;
    private String failureCategory;
    private String failureSummary;
    private String correlationId;
    private String eventId;
    private Long actorId;
    private String actorName;
    private int retryCount;
    private int maxRetries;
    private LocalDateTime nextRetryAt;
    private String provenanceChain;
    private boolean deduplicated;

    @Builder.Default
    private List<ActionExecutionDto> actionResults = new ArrayList<>();
}

