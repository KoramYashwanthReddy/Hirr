package com.hyrrapp.modules.referral.budget.dto;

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
public class ReferralFinancialLimitsDto {
    private Long id;
    private Long companyId;
    private Long campaignId;
    private String currency;
    private BigDecimal maxMonthlySpend;
    private BigDecimal currentMonthlySpend;
    private LocalDateTime currentSpendPeriodStart;
    private LocalDateTime currentSpendPeriodEnd;
    private BigDecimal maxIndividualReservation;
    private BigDecimal maxOutstandingReservationsAmount;
    private boolean isFinancialLocked;
    private String financialLockReason;
    private LocalDateTime financialLockedAt;
    private Long lockedByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

