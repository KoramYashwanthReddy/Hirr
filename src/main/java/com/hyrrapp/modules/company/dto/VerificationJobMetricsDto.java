package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationJobMetricsDto {

    private long totalJobs;
    private long queuedCount;
    private long processingCount;
    private long retryWaitCount;
    private long completedCount;
    private long failedCount;
    private long deadLetterCount;
    private long cancelledCount;
    private Long oldestPendingSeconds;
    private String healthStatus;
    private LocalDateTime timestamp;
}
