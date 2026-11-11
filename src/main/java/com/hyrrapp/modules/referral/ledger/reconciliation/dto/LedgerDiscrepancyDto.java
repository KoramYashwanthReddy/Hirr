package com.hyrrapp.modules.referral.ledger.reconciliation.dto;

import com.hyrrapp.modules.referral.ledger.reconciliation.enums.FinancialRecordType;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyCategory;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancySeverity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerDiscrepancyDto {

    private Long id;
    private String discrepancyReference;
    private String fingerprint;
    private Long reconciliationRunId;
    private String runReference;
    private Long companyId;
    private LedgerDiscrepancyCategory category;
    private LedgerDiscrepancySeverity severity;
    private FinancialRecordType financialRecordType;
    private String financialRecordId;
    private String expectedCondition;
    private String observedCondition;
    private BigDecimal discrepancyAmount;
    private String currency;
    private LedgerDiscrepancyStatus status;
    private String resolutionReference;
    private String investigationNotes;
    private LocalDateTime firstDetectedAt;
    private LocalDateTime lastDetectedAt;
    private LocalDateTime resolvedAt;
    private Long resolvedByUserId;
    private LocalDateTime createdAt;
}

