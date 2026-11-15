package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunicationDeliverySummaryDto {

    private long totalDeliveries;
    private long pendingCount;
    private long processingCount;
    private long acceptedCount;
    private long deliveredCount;
    private long retryScheduledCount;
    private long failedRetryableCount;
    private long failedPermanentCount;
    private long deadLetterCount;
    private long cancelledCount;
    private long unknownOutcomeCount;

    @Builder.Default
    private Map<String, Long> channelBreakdown = new HashMap<>();
}

