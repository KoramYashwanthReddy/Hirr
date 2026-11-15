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
public class WorkflowExecutionRecordDto {
    private Long id;
    private String executionId;
    private String runId;
    private String roleName;
    private String workflowKey;
    private String workflowName;
    private String status;
    private Long durationMs;
    private String initialState;
    private String targetState;
    private Integer assertionsPassed;
    private Integer assertionsFailed;
    private String details;
    private OffsetDateTime executedAt;
}

