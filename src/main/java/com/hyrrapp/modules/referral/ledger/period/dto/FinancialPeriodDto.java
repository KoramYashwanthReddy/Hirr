package com.hyrrapp.modules.referral.ledger.period.dto;

import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodStatus;
import com.hyrrapp.modules.referral.ledger.period.enums.FinancialPeriodType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialPeriodDto {

    private Long id;
    private String periodReference;
    private Long companyId;
    private String periodName;
    private FinancialPeriodType periodType;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private String currency;
    private FinancialPeriodStatus status;
    private LocalDateTime closedAt;
    private Long closedByUserId;
    private LocalDateTime reopenedAt;
    private Long reopenedByUserId;
    private String reopenReason;
    private Long closingReconciliationRunId;
    private Long latestSnapshotId;
    private Integer latestSnapshotVersion;
    private String closingNotes;
    private String failureReason;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

