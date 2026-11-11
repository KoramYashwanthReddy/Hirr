package com.hyrrapp.modules.referral.ledger.reconciliation.dto;

import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationRunStatus;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationScope;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationType;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.ReconciliationTrigger;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerReconciliationRunDto {

    private Long id;
    private String runReference;
    private LedgerReconciliationType reconciliationType;
    private LedgerReconciliationScope scope;
    private Long companyId;
    private LedgerReconciliationRunStatus status;
    private Integer recordsExamined;
    private Integer discrepanciesDetected;
    private Integer checksPassed;
    private Integer checksFailed;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private Long initiatedByUserId;
    private ReconciliationTrigger triggerType;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String summaryNotes;
    private String failureReason;
    private String idempotencyKey;
    private LocalDateTime createdAt;
}

