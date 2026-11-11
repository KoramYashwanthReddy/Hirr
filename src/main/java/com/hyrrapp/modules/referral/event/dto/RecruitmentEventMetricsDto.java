package com.hyrrapp.modules.referral.event.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentEventMetricsDto {
    private long pendingOutboxCount;
    private long dispatchedOutboxCount;
    private long failedOutboxCount;
    private long deadLetterCount;
    private long unresolvedFailuresCount;
    private double averageProcessingLatencyMs;
    private LocalDateTime collectedAt;
}

