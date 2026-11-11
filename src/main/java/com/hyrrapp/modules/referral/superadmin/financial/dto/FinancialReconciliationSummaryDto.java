package com.hyrrapp.modules.referral.superadmin.financial.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReconciliationSummaryDto {

    private Long latestRunId;
    private String latestRunReference;
    private LocalDateTime latestRunStartedAt;
    private LocalDateTime latestRunCompletedAt;
    private String latestRunStatus;

    private int totalFindingsCount;
    private int openFindingsCount;
    private int resolvedFindingsCount;
    private BigDecimal totalDiscrepantCreditsDelta;

    private Map<String, Long> findingsByCategory;
    private boolean requiresAttention;
    private String triggerMode;
}

