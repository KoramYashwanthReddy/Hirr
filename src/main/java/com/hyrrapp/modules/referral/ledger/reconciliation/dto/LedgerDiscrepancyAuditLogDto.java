package com.hyrrapp.modules.referral.ledger.reconciliation.dto;

import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerDiscrepancyAuditLogDto {

    private Long id;
    private Long discrepancyId;
    private String action;
    private LedgerDiscrepancyStatus previousStatus;
    private LedgerDiscrepancyStatus newStatus;
    private Long performedByUserId;
    private String notes;
    private LocalDateTime createdAt;
}

