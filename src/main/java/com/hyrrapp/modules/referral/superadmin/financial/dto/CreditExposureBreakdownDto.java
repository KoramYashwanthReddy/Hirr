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
public class CreditExposureBreakdownDto {

    private BigDecimal promisedPendingObligations;
    private BigDecimal issuedAvailableExposure;
    private BigDecimal issuedReservedExposure;
    private BigDecimal totalIssuedExposure;

    private BigDecimal historicalConsumed;
    private BigDecimal historicalExpired;
    private BigDecimal historicalReversed;
    private BigDecimal historicalRefunded;

    private BigDecimal reconciledLedgerBalance;
    private BigDecimal unreconciledDelta;

    @Builder.Default
    private String unit = "HC";

    @Builder.Default
    private String accountingNotice = "Hirr Credits (HC) are internal platform utility points and do not represent a legal cash liability or currency debt. Balances are redeemable strictly for platform services, recruitment boosts, and subscriptions.";

    private LocalDateTime evaluatedAt;
}

