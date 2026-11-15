package com.hyrrapp.common.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowVerificationRunDto {
    private Long id;
    private String runId;
    private String moduleCode;
    private String status;
    private String targetEnvironment;
    private Integer totalWorkflows;
    private Integer passedWorkflows;
    private Integer failedWorkflows;
    private Long durationMs;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private String executedBy;
    private String summary;
}

