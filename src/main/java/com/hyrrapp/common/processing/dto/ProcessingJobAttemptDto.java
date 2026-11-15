package com.hyrrapp.common.processing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessingJobAttemptDto {
    private Long id;
    private String attemptId;
    private String jobId;
    private Integer attemptNumber;
    private String workerId;
    private Instant startedAt;
    private Instant completedAt;
    private String outcome;
    private String errorCategory;
    private String errorMessage;
    private Long durationMs;
}

