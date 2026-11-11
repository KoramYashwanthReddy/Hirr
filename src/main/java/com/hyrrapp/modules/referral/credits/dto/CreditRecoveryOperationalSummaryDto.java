package com.hyrrapp.modules.referral.credits.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditRecoveryOperationalSummaryDto {
    private Long companyId;
    private long pendingRecoveryCasesCount;
    private long retryPendingCasesCount;
    private long manualReviewCasesCount;
    private long reconciledCasesCount;
    private long failedCasesCount;

    private long openFindingsCount;
    private long manualReviewFindingsCount;
    private long autoRepairedFindingsCount;
    private long manuallyResolvedFindingsCount;

    private Map<String, Long> recoveryCasesByState;
    private Map<String, Long> openFindingsByCategory;
    private List<CreditReconciliationRunResultDto> recentRuns;
    private LocalDateTime generatedAt;
}

