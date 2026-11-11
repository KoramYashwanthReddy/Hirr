package com.hyrrapp.modules.referral.superadmin.financial.dto;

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
public class TenantCreditSummaryDto {

    private Long companyId;
    private String companyName;

    private BigDecimal periodCreditsIssued;
    private BigDecimal periodCreditsConsumed;

    private BigDecimal currentAvailableBalance;
    private BigDecimal currentReservedBalance;
    private BigDecimal pendingObligations;

    private BigDecimal periodCreditsExpired;
    private BigDecimal periodCreditsReversed;

    private BigDecimal campaignAllocatedBudget;
    private BigDecimal campaignRemainingBudget;

    private BigDecimal monetaryFundedBalance;
    private String monetaryCurrency;

    private String reconciliationStatus;
    private int unresolvedExceptionCount;
    private LocalDateTime lastReconciledAt;
}

