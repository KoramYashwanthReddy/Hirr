package com.hyrrapp.modules.messaging.reliability.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessagingReliabilitySummaryDto {
    private String brokerStatus; // UP, DEGRADED, DOWN
    private long outboxPendingCount;
    private long outboxProcessingCount;
    private long outboxDeadLetterCount;
    private long oldestOutboxAgeSeconds;
    private long dlqActiveCount;
    private long dlqQuarantinedCount;
    private long totalReplayedCount;
    private long lastReconciliationInconsistencies;
    private String lastReconciliationStatus;
    private LocalDateTime lastReconciliationTime;
    private boolean backpressureActive;
    private int pausedConsumersCount;
    private LocalDateTime timestamp;
}

