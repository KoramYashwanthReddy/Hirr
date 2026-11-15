package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryGovernanceSummaryDto {
    private String outboxPattern;
    private String atomicityGuarantee;
    private String dispatcherMechanism;
    private String consumerIdempotency;
    private int totalOutboxEvents;
    private int pendingCount;
    private int processingCount;
    private int publishedCount;
    private int failedCount;
    private int deadLetterCount;
    private int totalInboxRecords;
    private int duplicateDeliveriesPrevented;
    private int avgDispatchLatencyMs;
    private int oldestPendingAgeSeconds;
    private String lastSuccessfulDispatchTimestamp;
}

