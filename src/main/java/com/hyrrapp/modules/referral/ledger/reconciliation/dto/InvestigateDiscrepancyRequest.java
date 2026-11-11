package com.hyrrapp.modules.referral.ledger.reconciliation.dto;

import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestigateDiscrepancyRequest {

    @NotNull(message = "New status is required")
    private LedgerDiscrepancyStatus status;

    private String investigationNotes;

    private String resolutionReference;
}

