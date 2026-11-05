package com.hyrrapp.notification.subscription;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Module 29: Summary of a Bounded Batch Reconciliation Job.
 */
@Getter
@Builder
public class ReconciliationBatchSummary {

    private final int totalInspected;
    private final int reconciledCount;
    private final int inSyncCount;
    private final int skippedCount;
    private final int failedCount;
    private final LocalDateTime startedAt;
    private final LocalDateTime completedAt;
}

