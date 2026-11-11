package com.hyrrapp.modules.referral.ledger.reconciliation.dto;

import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationScope;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiateLedgerReconciliationRequest {

    private Long companyId;

    @NotNull(message = "Reconciliation type is required")
    @Builder.Default
    private LedgerReconciliationType reconciliationType = LedgerReconciliationType.FULL_END_TO_END;

    @NotNull(message = "Scope is required")
    @Builder.Default
    private LedgerReconciliationScope scope = LedgerReconciliationScope.COMPANY_SPECIFIC;

    private LocalDateTime periodStart;

    private LocalDateTime periodEnd;

    private String summaryNotes;

    private String idempotencyKey;
}

