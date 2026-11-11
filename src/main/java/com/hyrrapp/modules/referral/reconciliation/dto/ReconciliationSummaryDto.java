package com.hyrrapp.modules.referral.reconciliation.dto;

import com.hyrrapp.modules.referral.reconciliation.enums.ReconciliationRunStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationSummaryDto {
    private Long companyId;
    private LocalDateTime latestRunAt;
    private ReconciliationRunStatus latestRunStatus;
    private Long totalRuns;
    private Long openDiscrepanciesCount;
    private Long criticalDiscrepanciesCount;
    private Long highDiscrepanciesCount;
    private Long mediumDiscrepanciesCount;
    private Long lowDiscrepanciesCount;
}

