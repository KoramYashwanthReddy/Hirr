package com.hyrrapp.modules.referral.outbox.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralOutboxMetricsDto {
    private long pendingCount;
    private long processingCount;
    private long deadLetterCount;
    private long processedCount;
    private Long oldestUnpublishedAgeSeconds;
    private long totalPublishedSuccessCount;
    private long totalReplayedCount;
}

