package com.hyrrapp.modules.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditExecutionResultDto {
    private Long runId;
    private String executedBy;
    private String actorRole;
    private Integer readinessScore;
    private Integer totalFindings;
    private Integer criticalFindings;
    private Long executionDurationMs;
    private String status;
    private LocalDateTime timestamp;
}
