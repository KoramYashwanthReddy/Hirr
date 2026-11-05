package com.hyrrapp.modules.billing.reconciliation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReconciliationRunSummaryDto {

    private String runId;
    private int totalSubscriptionsScanned;
    private int discrepanciesFound;
    private int discrepanciesResolved;
    private int manualReviewRequired;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private boolean dryRun;
}

