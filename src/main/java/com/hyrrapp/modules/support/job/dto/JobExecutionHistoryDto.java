package com.hyrrapp.modules.support.job.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobExecutionHistoryDto {
    private String historyId;
    private String jobId;
    private Integer attemptNumber;
    private String workerId;
    private Instant startedAt;
    private Instant completedAt;
    private String outcome;
    private String errorCategory;
    private String safeErrorSummary;
    private Long executionDurationMs;
    private Instant createdAt;
}

