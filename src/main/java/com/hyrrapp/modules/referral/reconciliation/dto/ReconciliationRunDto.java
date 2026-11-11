package com.hyrrapp.modules.referral.reconciliation.dto;

import com.hyrrapp.modules.referral.reconciliation.enums.ExecutionTrigger;
import com.hyrrapp.modules.referral.reconciliation.enums.ReconciliationRunStatus;
import com.hyrrapp.modules.referral.reconciliation.enums.ReconciliationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationRunDto {
    private Long id;
    private String reconciliationReference;
    private Long companyId;
    private Long campaignId;
    private ReconciliationScope reconciliationScope;
    private ReconciliationRunStatus status;
    private Integer recordsExamined;
    private Integer discrepanciesDetected;
    private Integer discrepanciesResolved;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Long initiatedByUserId;
    private ExecutionTrigger executionTrigger;
    private LocalDateTime snapshotCutoff;
    private String summaryNotes;
    private String failureReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

