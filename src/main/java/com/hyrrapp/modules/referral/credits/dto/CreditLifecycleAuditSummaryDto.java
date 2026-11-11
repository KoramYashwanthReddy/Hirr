package com.hyrrapp.modules.referral.credits.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Diagnostic metrics and balance audit summary for Hirr Credits lifecycle management.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreditLifecycleAuditSummaryDto {

    private Long companyId;
    private LocalDateTime evaluatedAt;

    private long totalPendingAwards;
    private BigDecimal totalPendingCredits;

    private long totalAvailableAwards;
    private BigDecimal totalAvailableCredits;

    private long totalExpiredAwards;
    private BigDecimal totalExpiredCredits;

    private long overdueMaturationAwardsCount;
    private BigDecimal overdueMaturationCredits;

    private long overdueExpirationAwardsCount;
    private BigDecimal overdueExpirationCredits;

    private long fraudBlockedAwardsCount;
    private BigDecimal fraudBlockedCredits;

    private long failedLifecycleAwardsCount;
}

